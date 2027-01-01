package com.ellifo.backend.service;

import com.ellifo.backend.constants.MessageChannel;
import com.ellifo.backend.constants.SentMessageStatus;
import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.PlatformAdminMessageRequestDto;
import com.ellifo.backend.entity.ContactEnquiry;
import com.ellifo.backend.entity.MessageTemplate;
import com.ellifo.backend.entity.PlatformAdminMessage;
import com.ellifo.backend.repository.ContactEnquiryRepository;
import com.ellifo.backend.repository.MessageTemplateRepository;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.repository.PlatformAdminMessageRepository;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlatformAdminMessageService {
  private final PlatformAdminMessageRepository messages;
  private final ContactEnquiryRepository enquiries;
  private final OrganizationRepository organizations;
  private final MessageTemplateRepository templates;
  private final CurrentUserService currentUser;
  private final JavaMailSender mail;
  @Value("${spring.mail.username:}") private String emailFrom;

  public Map<Integer, Map<String, Object>> followups(Collection<Integer> enquiryIds) {
    Map<Integer, Map<String, Object>> summaries = new HashMap<>();
    if (!enquiryIds.isEmpty()) {
      for (Object[] row : messages.followupSummary(enquiryIds)) {
        summaries.put(((Number) row[0]).intValue(),
            Map.of("email", row[1], "whatsapp", row[2], "last_at", row[3]));
      }
    }
    return summaries;
  }

  public ApiResponseDto<?> history(String search, String channel, String status, int limit, Integer enquiryId) {
    String channelFilter = filter(channel, List.of("EMAIL", "WHATSAPP"), "channel");
    String statusFilter = filter(status, List.of("SENT", "OPENED", "FAILED", "INVALID"), "status");
    if (enquiryId != null && !enquiries.existsById(enquiryId))
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Contact enquiry not found");
    var page = messages.findHistory(search == null ? "" : search.trim().toLowerCase(Locale.ROOT),
        channelFilter == null ? null : MessageChannel.valueOf(channelFilter),
        statusFilter == null ? null : SentMessageStatus.valueOf(statusFilter), enquiryId,
        PageRequest.of(0, Math.max(1, Math.min(limit, 500)),
            Sort.by(Sort.Direction.DESC, "createdAt", "id")));
    Map<Integer, ContactEnquiry> contacts = new HashMap<>();
    enquiries.findAllById(page.getContent().stream().map(PlatformAdminMessage::getEnquiryId)
        .filter(Objects::nonNull).distinct().toList()).forEach(e -> contacts.put(e.getId(), e));
    return ApiResponseDto.success(page.getContent().stream()
        .map(m -> response(m, contacts.get(m.getEnquiryId()))).toList())
        .withExtra("count", page.getTotalElements());
  }

  @Transactional
  public ApiResponseDto<?> send(String channel, PlatformAdminMessageRequestDto request) {
    if ("EMAIL".equals(channel) && (request.subject() == null || request.subject().isBlank()
        || request.subject().contains("\r") || request.subject().contains("\n")))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A single-line email subject is required");
    if ("EMAIL".equals(channel) && emailFrom.isBlank())
      throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Email sending is not configured");
    List<String> recipients = Arrays.stream(request.to().split("[,;\\r\\n]+"))
        .map(String::trim).filter(s -> !s.isEmpty()).distinct().toList();
    if (recipients.isEmpty() || recipients.size() > 50 || recipients.stream().anyMatch(r -> r.length() > 255))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide between 1 and 50 recipients, each at most 255 characters");
    ContactEnquiry enquiry = request.enquiryId() == null ? null : enquiries.findById(request.enquiryId())
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contact enquiry not found"));
    if (request.organizationId() != null && !organizations.existsById(request.organizationId()))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Organization not found");
    MessageTemplate template = request.templateId() == null ? null : templates
        .findByIdAndOrganizationId(request.templateId(), MessageTemplateService.PLATFORM_ORGANIZATION_ID)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Message template not found"));
    if (template != null && !channel.equals(template.getChannel().name()))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message template channel does not match");
    String sender = currentUser.requireUser(currentUser.userId()).getEmail();
    List<Map<String, Object>> rows = new ArrayList<>();
    List<Map<String, String>> links = new ArrayList<>();
    List<String> invalid = new ArrayList<>();
    int successful = 0;
    for (String recipient : recipients) {
      var message = new PlatformAdminMessage();
      message.setChannel(MessageChannel.valueOf(channel)); message.setRecipient(recipient); message.setSubject(request.subject());
      message.setBody(request.body()); message.setEnquiryId(request.enquiryId());
      message.setTemplateId(request.templateId());
      message.setTemplateName(template == null ? null : template.getName()); message.setSentBy(sender);
      message.setStatus(SentMessageStatus.INVALID);
      if ("EMAIL".equals(channel)) {
        if (!validEmail(recipient)) {
          message.setError("Invalid email address"); invalid.add(recipient);
        } else {
          try {
            var mime = mail.createMimeMessage();
            var helper = new MimeMessageHelper(mime, false, StandardCharsets.UTF_8.name());
            helper.setFrom(emailFrom); helper.setTo(recipient); helper.setSubject(request.subject());
            helper.setText(request.body(), request.body().matches("(?s).*<[/]?[A-Za-z][^>]*>.*"));
            mail.send(mime);
            message.setStatus(SentMessageStatus.SENT); successful++;
          } catch (MailException | MessagingException ex) {
            message.setStatus(SentMessageStatus.FAILED); message.setError("Email delivery failed. Check the mail server configuration and recipient.");
          }
        }
      } else {
        String phone = recipient.replaceAll("[\\s()+.\\-]", "");
        if (phone.matches("[0-9]{10}")) phone = "91" + phone;
        if (!phone.matches("[1-9][0-9]{7,14}")) {
          message.setError("Invalid WhatsApp number"); invalid.add(recipient);
        } else {
          // This records link preparation, not delivery: the administrator presses Send in WhatsApp.
          message.setStatus(SentMessageStatus.OPENED); message.setRecipient(phone); successful++;
          links.add(Map.of("phone", phone, "url", "https://wa.me/" + phone + "?text="
              + URLEncoder.encode(request.body(), StandardCharsets.UTF_8)));
        }
      }
      rows.add(response(messages.save(message), enquiry));
    }
    return new ApiResponseDto<>(successful > 0,
        "EMAIL".equals(channel) ? successful + " email(s) sent; " + (recipients.size() - successful) + " failed or invalid"
            : successful + " WhatsApp link(s) prepared", rows)
        .withExtra("links", links).withExtra("invalid", invalid);
  }

  private boolean validEmail(String value) {
    try {
      var address = new InternetAddress(value, true);
      address.validate();
      return value.equals(address.getAddress()) && value.contains("@") && !value.contains("\r") && !value.contains("\n");
    } catch (MessagingException ex) { return false; }
  }

  private String filter(String value, List<String> allowed, String name) {
    if (value == null || value.isBlank()) return null;
    String normalized = value.trim().toUpperCase(Locale.ROOT);
    if (!allowed.contains(normalized)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid message " + name);
    return normalized;
  }

  private Map<String, Object> response(PlatformAdminMessage m, ContactEnquiry enquiry) {
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("id", m.getId()); row.put("channel", m.getChannel()); row.put("recipient", m.getRecipient());
    row.put("subject", m.getSubject()); row.put("body", m.getBody()); row.put("status", m.getStatus());
    row.put("error", m.getError()); row.put("sent_by", m.getSentBy());
    row.put("enquiry_id", m.getEnquiryId()); row.put("template_id", m.getTemplateId());
    row.put("template_name", m.getTemplateName()); row.put("created_at", m.getCreatedAt());
    row.put("enquiry", enquiry == null ? null : Map.of("id", enquiry.getId(), "name", enquiry.getName()));
    return row;
  }
}
