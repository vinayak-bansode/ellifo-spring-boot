package com.ellifo.backend.service;

import com.ellifo.backend.entity.Notification;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.Student;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.NotificationRepository;
import com.ellifo.backend.repository.StudentRepository;
import com.ellifo.backend.repository.StudentStandardRepository;
import com.ellifo.backend.repository.UserRepository;
import jakarta.persistence.EntityManager;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotificationDispatchService {
  private final EmailService emailService;
  private final NotificationRepository notifications;
  private final StudentRepository students;
  private final StudentStandardRepository enrollments;
  private final UserRepository users;
  private final EntityManager entityManager;

  @Transactional
  public void dispatch(NotificationEvent event) {
    Set<String> recipients = recipients(event);
    for (String recipient : recipients) {
      try {
        emailService.sendHtml(recipient, event.title(), html(event.body()));
        save(event, true);
      } catch (RuntimeException error) {
        save(event, false);
        org.slf4j.LoggerFactory.getLogger(NotificationDispatchService.class)
            .error("Email delivery failed for {}", recipient, error);
      }
    }
  }

  private Set<String> recipients(NotificationEvent event) {
    Set<String> result = new LinkedHashSet<>();
    switch (event.recipientMode()) {
      case "ADMIN" -> users.findAllByOrganization_IdAndRoleIgnoreCase(
          event.organizationId(), "ADMIN").stream()
          .filter(User::isActive).map(User::getEmail).forEach(result::add);
      case "TEACHER" -> event.recipientIds().stream()
          .map(id -> users.findByIdAndOrganization_Id(id, event.organizationId()))
          .flatMap(java.util.Optional::stream).filter(User::isActive)
          .map(User::getEmail).forEach(result::add);
      case "SELECTED_STUDENTS", "STANDARD_STUDENTS", "ABSENT" -> {
        List<Integer> ids = event.recipientIds();
        if ("STANDARD_STUDENTS".equals(event.recipientMode()))
          ids = (event.academicYearId() == null
              ? enrollments.findAllByOrganization_IdAndStandard_IdIn(
                  event.organizationId(), event.standardIds())
              : enrollments.findAllByStandard_IdInAndOrganization_IdAndAcademicYear_Id(
                  event.standardIds(), event.organizationId(), event.academicYearId())).stream()
              .map(row -> row.getStudent().getId()).toList();
        if ("ABSENT".equals(event.recipientMode()))
          ids = event.recipientIds();
        for (Student student : students.findAllByOrganization_IdAndIdIn(event.organizationId(), ids)) {
          addStudent(result, student, true);
        }
      }
      case "ALL_ACCESSIBLE" -> {
        if (event.targetAudience().isEmpty()) {
          users.findAllByOrganization_Id(event.organizationId()).stream()
              .filter(User::isActive).map(User::getEmail).forEach(result::add);
          students.findAllByOrganization_IdAndStatusIgnoreCase(event.organizationId(), "ACTIVE")
              .forEach(student -> addStudent(result, student, true));
        } else {
          for (var row : enrollments.findAllByOrganization_IdAndStandard_IdIn(
              event.organizationId(), event.targetAudience()))
            addStudent(result, row.getStudent(), true);
        }
      }
      default -> { }
    }
    result.removeIf(value -> value == null || value.isBlank());
    return result;
  }

  private void addStudent(Set<String> result, Student student, boolean includeParent) {
    if (student.getEmail() != null) result.add(student.getEmail());
    if (includeParent) {
      if (student.getParentEmail() != null) result.add(student.getParentEmail());
      if (student.getFatherEmail() != null) result.add(student.getFatherEmail());
      if (student.getMotherEmail() != null) result.add(student.getMotherEmail());
    }
  }

  private void save(NotificationEvent event, boolean sent) {
    Notification row = new Notification();
    row.setOrganization(entityManager.getReference(Organization.class, event.organizationId()));
    row.setTitle(event.title());
    row.setBody(event.body());
    row.setType(event.type());
    row.setReferenceId(event.referenceId());
    row.setTargetType("email");
    row.setSentBy(event.sentBy());
    row.setEmailSent(sent);
    row.setPushSent(false);
    notifications.save(row);
  }

  private String html(String body) {
    return "<div style=\"font-family:Arial,sans-serif;line-height:1.5\">"
        + body.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\n", "<br>") + "</div>";
  }
}
