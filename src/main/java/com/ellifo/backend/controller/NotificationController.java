package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.Notification;
import com.ellifo.backend.repository.*;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.service.CurrentUserService;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/notifications")
@RequiredArgsConstructor
public class NotificationController {
  private final NotificationRepository repository;
  private final CurrentUserService current;
  private final OrganizationRepository organizations;
  private final UserRepository users;

  @PostMapping("/send")
  @RequiresPermission("SEND_NOTIFICATION")
  public ApiResponseDto<?> send(@RequestBody Map<String, Object> b) {
    String title = str(b, "title"),
        body = str(b, "body"),
        type = Objects.requireNonNullElse(str(b, "type"), "general"),
        target = Objects.requireNonNullElse(str(b, "target_type"), "org");
    if (title == null || body == null)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "title and body are required");
    if (!List.of(
            "academic_planner",
            "attendance",
            "homework",
            "exam",
            "timetable",
            "enquiry",
            "admission",
            "general")
        .contains(type))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid notification type");
    if (!List.of("org", "class", "subject", "user").contains(target))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid target_type");
    Notification n = new Notification();
    n.setOrganization(organizations.findById(current.organizationId()).orElseThrow());
    n.setTitle(title);
    n.setBody(body);
    n.setType(type);
    n.setTargetType(target);
    n.setTargetId(integer(b.get("target_id")));
    n.setReferenceId(integer(b.get("reference_id")));
    n.setSentBy(current.userId());
    n.setExtraData(object(b.get("extra_data")));
    n.setPushSent(false);
    n.setEmailSent(false);
    return ApiResponseDto.success("Notification queued", map(repository.save(n)))
        .withExtra("emailSent", false);
  }

  @GetMapping
  public ApiResponseDto<?> list(
      @RequestParam(required = false) String type,
      @RequestParam(defaultValue = "20") int limit,
      @RequestParam(defaultValue = "0") int offset) {
    var all =
        repository.findAllByOrganization_IdOrderByCreatedAtDesc(current.organizationId()).stream()
            .filter(n -> type == null || type.equals(n.getType()))
            .toList();
    int from = Math.min(all.size(), Math.max(0, offset)),
        to = Math.min(all.size(), from + Math.max(1, Math.min(limit, 100)));
    return ApiResponseDto.success(all.subList(from, to).stream().map(this::map).toList())
        .withExtra("total", all.size());
  }

  @GetMapping("/preferences")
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

  @PutMapping("/preferences")
  public ApiResponseDto<?> updatePreferences(@RequestBody Map<String, Object> b) {
    var u = current.requireUser(current.userId());
    Map<String, Object> p = defaults(u.getNotificationPreferences());
    if (b.containsKey("push_enabled"))
      p.put("push_enabled", Boolean.TRUE.equals(b.get("push_enabled")));
    if (b.get("categories") instanceof Map<?, ?> incoming) {
      Map<String, Object> cats = (Map<String, Object>) p.get("categories");
      incoming.forEach(
          (k, v) -> {
            if (cats.containsKey(String.valueOf(k)))
              cats.put(String.valueOf(k), Boolean.TRUE.equals(v));
          });
    }
    u.setNotificationPreferences(p);
    users.save(u);
    return ApiResponseDto.success("Notification preferences saved", p);
  }

  @GetMapping("/{id}")
  public ApiResponseDto<?> get(@PathVariable Integer id) {
    Notification n =
        repository
            .findByIdAndOrganization_Id(id, current.organizationId())
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));
    return ApiResponseDto.success(map(n));
  }

  private Map<String, Object> map(Notification n) {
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
    for (String k :
        List.of(
            "academic_planner",
            "attendance",
            "homework",
            "exam",
            "timetable",
            "enquiry",
            "admission",
            "general")) cats.put(k, true);
    if (old != null && old.get("categories") instanceof Map<?, ?> x)
      x.forEach(
          (k, v) -> {
            if (cats.containsKey(String.valueOf(k)))
              cats.put(String.valueOf(k), Boolean.TRUE.equals(v));
          });
    out.put("categories", cats);
    return out;
  }

  private String str(Map<String, Object> b, String k) {
    Object v = b.get(k);
    return v == null || String.valueOf(v).isBlank() ? null : String.valueOf(v);
  }

  private Integer integer(Object v) {
    try {
      return v == null ? null : Integer.valueOf(String.valueOf(v));
    } catch (Exception e) {
      return null;
    }
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> object(Object x) {
    return x instanceof Map<?, ?> ? (Map<String, Object>) x : null;
  }
}
