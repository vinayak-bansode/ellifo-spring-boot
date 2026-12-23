package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.MessageTemplateRequestDto;
import com.ellifo.backend.constants.MessageChannel;
import com.ellifo.backend.entity.MessageTemplate;
import com.ellifo.backend.repository.MessageTemplateRepository;
import java.time.Instant;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MessageTemplateService {
  private static final List<String> PLACEHOLDERS =
      List.of("name", "email", "phone", "subject", "message", "date");
  private final MessageTemplateRepository repository;
  private final CurrentUserService currentUser;

  @Transactional(readOnly = true)
  public ApiResponseDto<?> list(String channel, Boolean active) {
    List<MessageTemplate> rows = repository.findFilteredByOrganization(
        currentUser.organizationId(),
        channel == null || channel.isBlank() ? null : MessageChannel.valueOf(channel.trim().toUpperCase(Locale.ROOT)),
        active);
    return ApiResponseDto.success(rows.stream().map(this::toMessageTemplateResponse).toList())
        .withExtra("placeholders", PLACEHOLDERS);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> get(Integer id) {
    return ApiResponseDto.success(toMessageTemplateResponse(requireMessageTemplate(id)));
  }

  @Transactional
  public ApiResponseDto<?> create(MessageTemplateRequestDto body) {
    MessageTemplate t = new MessageTemplate();
    t.setOrganizationId(currentUser.organizationId());
    t.setCreatedBy(currentUser.requireUser(currentUser.userId()).getEmail());
    t.setCreatedAt(Instant.now());
    applyTemplateRequest(t, body);
    repository.save(t);
    return ApiResponseDto.success("Template saved", toMessageTemplateResponse(t));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, MessageTemplateRequestDto body) {
    MessageTemplate t = requireMessageTemplate(id);
    applyTemplateRequest(t, body);
    t.setUpdatedAt(Instant.now());
    return ApiResponseDto.success("Template updated", toMessageTemplateResponse(repository.save(t)));
  }

  @Transactional
  public ApiResponseDto<?> delete(Integer id) {
    repository.delete(requireMessageTemplate(id));
    return ApiResponseDto.success("Template deleted", null);
  }

  private MessageTemplate requireMessageTemplate(Integer id) {
    return repository
        .findByIdAndOrganizationId(id, currentUser.organizationId())
        .orElseThrow(() -> new IllegalArgumentException("Template not found"));
  }

  private void applyTemplateRequest(MessageTemplate t, MessageTemplateRequestDto b) {
    MessageChannel channel =
        b.getChannel() == null
            ? t.getChannel()
            : b.getChannel();
    String name = b.getName() == null ? t.getName() : b.getName().trim();
    String subject =
        b.getSubject() == null ? t.getSubject() : b.getSubject().trim();
    String body = b.getBody() == null ? t.getBody() : b.getBody().trim();
    if (channel == MessageChannel.EMAIL && (subject == null || subject.isBlank()))
      throw new IllegalArgumentException("Email subject is required");
    t.setChannel(channel);
    t.setName(name);
    t.setSubject(channel == MessageChannel.EMAIL ? subject : null);
    t.setBody(body);
    if (b.getActive() != null) t.setActive(b.getActive());
  }

  private Map<String, Object> toMessageTemplateResponse(MessageTemplate t) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", t.getId());
    m.put("organization_id", t.getOrganizationId());
    m.put("channel", t.getChannel());
    m.put("name", t.getName());
    m.put("subject", t.getSubject());
    m.put("body", t.getBody());
    m.put("is_active", t.isActive());
    m.put("created_by", t.getCreatedBy());
    m.put("created_at", t.getCreatedAt());
    m.put("updated_at", t.getUpdatedAt());
    return m;
  }
}
