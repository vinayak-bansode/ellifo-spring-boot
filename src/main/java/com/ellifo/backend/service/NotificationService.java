package com.ellifo.backend.service;

import org.springframework.stereotype.Service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.NotificationSendRequestDto;
import com.ellifo.backend.dto.NotificationPreferencesRequestDto;
import com.ellifo.backend.entity.Notification;
import com.ellifo.backend.constants.NotificationTargetType;
import com.ellifo.backend.constants.NotificationType;
import com.ellifo.backend.repository.*;
import jakarta.persistence.EntityManager;
import com.ellifo.backend.security.RequiresPermission;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotificationService {
  private final NotificationRepository repository;
  private final CurrentUserService current;
  private final UserRepository users;
  private final EntityManager entityManager;

  @Transactional
  public ApiResponseDto<?> send(NotificationSendRequestDto request) {
    Notification n = new Notification();
    n.setOrganization(entityManager.getReference(com.ellifo.backend.entity.Organization.class, current.organizationId()));
    n.setTitle(request.title());
    n.setBody(request.body());
    n.setType(request.type().value());
    n.setTargetType(request.targetType().value());
    n.setTargetId(request.targetId());
    n.setReferenceId(request.referenceId());
    n.setSentBy(current.userId());
    n.setExtraData(request.extraData());
    n.setPushSent(false);
    n.setEmailSent(false);
    return ApiResponseDto.success("Notification queued", toNotificationResponse(repository.save(n)))
        .withExtra("emailSent", false);
  }

  public ApiResponseDto<?> list(
      String type,
      int limit,
      int offset) {
    int safeLimit = Math.max(1, Math.min(limit, 100));
    int safeOffset = Math.max(0, offset);
    var page = repository.findFilteredByOrganization(
        current.organizationId(), type,
        PageRequest.of(safeOffset / safeLimit, safeLimit, Sort.by(Sort.Direction.DESC, "createdAt")));
    int inPageOffset = safeOffset % safeLimit;
    var content = page.getContent().stream().skip(inPageOffset).map(this::toNotificationResponse).toList();
    return ApiResponseDto.success(content).withExtra("total", page.getTotalElements());
  }

  public ApiResponseDto<?> preferences() {
    var u = current.requireUser(current.userId());
    Map<String, Object> p = defaults(u.getNotificationPreferences());
    p.put(
        "available",
        List.of(
            Map.of("key", "academic_planner", "label", "Academic Planner"),
            Map.of("key", "attendance", "label", "Attendance"),
            Map.of("key", "homework", "label", "Homework"),
            Map.of("key", "exam", "label", "Exams"),
            Map.of("key", "timetable", "label", "Timetable"),
            Map.of("key", "general", "label", "General")));
    return ApiResponseDto.success(p);
  }

  @Transactional
  public ApiResponseDto<?> updatePreferences(NotificationPreferencesRequestDto request) {
    var u = current.requireUser(current.userId());
    Map<String, Object> p = defaults(u.getNotificationPreferences());
    if (request.pushEnabled() != null)
      p.put("push_enabled", request.pushEnabled());
    if (request.categories() != null) {
      Map<String, Object> cats = (Map<String, Object>) p.get("categories");
      request.categories().forEach(
          (k, v) -> {
            if (cats.containsKey(String.valueOf(k)))
              cats.put(String.valueOf(k), Boolean.TRUE.equals(v));
          });
    }
    u.setNotificationPreferences(p);
    users.save(u);
    return ApiResponseDto.success("Notification preferences saved", p);
  }

  public ApiResponseDto<?> get(Integer id) {
    Notification n = repository
        .findByIdAndOrganization_Id(id, current.organizationId())
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));
    return ApiResponseDto.success(toNotificationResponse(n));
  }

  private Map<String, Object> toNotificationResponse(Notification n) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", n.getId());
    m.put("organization_id", n.getOrganization().getId());
    m.put("title", n.getTitle());
    m.put("body", n.getBody());
    m.put("type", n.getType());
    m.put("action", n.getAction());
    m.put("reference_id", n.getReferenceId());
    m.put("target_type", n.getTargetType());
    m.put("target_id", n.getTargetId());
    m.put("extra_data", n.getExtraData());
    m.put("sent_by", n.getSentBy());
    m.put("push_sent", n.getPushSent());
    m.put("email_sent", n.getEmailSent());
    m.put("created_at", n.getCreatedAt());
    return m;
  }

  private Map<String, Object> defaults(Map<String, Object> old) {
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("push_enabled", old == null || !Boolean.FALSE.equals(old.get("push_enabled")));
    Map<String, Object> cats = new LinkedHashMap<>();
    for (String k : List.of(
        "academic_planner",
        "attendance",
        "homework",
        "exam",
        "timetable",
        "enquiry",
        "admission",
        "general"))
      cats.put(k, true);
    if (old != null && old.get("categories") instanceof Map<?, ?> x)
      x.forEach(
          (k, v) -> {
            if (cats.containsKey(String.valueOf(k)))
              cats.put(String.valueOf(k), Boolean.TRUE.equals(v));
          });
    out.put("categories", cats);
    return out;
  }

}
