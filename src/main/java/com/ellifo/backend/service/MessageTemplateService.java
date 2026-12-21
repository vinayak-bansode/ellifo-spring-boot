package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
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
  public ApiResponseDto<?> list(Map<String, String> q) {
    List<MessageTemplate> rows =
        repository.findAllByOrganizationIdOrderByNameAsc(currentUser.organizationId());
    if (q.get("channel") != null)
      rows = rows.stream().filter(x -> x.getChannel().equalsIgnoreCase(q.get("channel"))).toList();
    if ("true".equals(q.get("active")))
      rows = rows.stream().filter(MessageTemplate::isActive).toList();
    return ApiResponseDto.success(rows.stream().map(this::view).toList())
        .withExtra("placeholders", PLACEHOLDERS);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> get(Integer id) {
    return ApiResponseDto.success(view(find(id)));
  }

  @Transactional
  public ApiResponseDto<?> create(Map<String, Object> body) {
    MessageTemplate t = new MessageTemplate();
    t.setOrganizationId(currentUser.organizationId());
    t.setCreatedBy(currentUser.requireUser(currentUser.userId()).getEmail());
    t.setCreatedAt(Instant.now());
    apply(t, body);
    repository.save(t);
    return ApiResponseDto.success("Template saved", view(t));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, Map<String, Object> body) {
    MessageTemplate t = find(id);
    apply(t, body);
    t.setUpdatedAt(Instant.now());
    return ApiResponseDto.success("Template updated", view(repository.save(t)));
  }

  @Transactional
  public ApiResponseDto<?> delete(Integer id) {
    repository.delete(find(id));
    return ApiResponseDto.success("Template deleted", null);
  }

  private MessageTemplate find(Integer id) {
    return repository
        .findByIdAndOrganizationId(id, currentUser.organizationId())
        .orElseThrow(() -> new IllegalArgumentException("Template not found"));
  }

  private void apply(MessageTemplate t, Map<String, Object> b) {
    String channel =
        b.get("channel") == null
            ? t.getChannel()
            : String.valueOf(b.get("channel")).trim().toUpperCase(Locale.ROOT);
    String name = b.get("name") == null ? t.getName() : String.valueOf(b.get("name")).trim();
    String subject =
        b.get("subject") == null ? t.getSubject() : String.valueOf(b.get("subject")).trim();
    String body = b.get("body") == null ? t.getBody() : String.valueOf(b.get("body")).trim();
    if (!Set.of("EMAIL", "WHATSAPP").contains(channel))
      throw new IllegalArgumentException("Channel must be EMAIL or WHATSAPP");
    if (name == null || name.isBlank())
      throw new IllegalArgumentException("Template name is required");
    if (body == null || body.isBlank())
      throw new IllegalArgumentException("Message text is required");
    if ("EMAIL".equals(channel) && (subject == null || subject.isBlank()))
      throw new IllegalArgumentException("Email subject is required");
    if (name.length() > 150 || (subject != null && subject.length() > 255))
      throw new IllegalArgumentException("Name or subject is too long");
    t.setChannel(channel);
    t.setName(name);
    t.setSubject("EMAIL".equals(channel) ? subject : null);
    t.setBody(body);
    if (b.containsKey("is_active")) t.setActive(!Boolean.FALSE.equals(b.get("is_active")));
  }

  private Map<String, Object> view(MessageTemplate t) {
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
