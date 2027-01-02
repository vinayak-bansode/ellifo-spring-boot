package com.ellifo.backend.service;

import com.ellifo.backend.entity.Notification;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.Student;
import com.ellifo.backend.entity.StudentStandard;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.NotificationRepository;
import com.ellifo.backend.repository.StudentRepository;
import com.ellifo.backend.repository.StudentStandardRepository;
import com.ellifo.backend.repository.UserRepository;
import com.ellifo.backend.repository.TeacherStandardSubjectRepository;
import jakarta.persistence.EntityManager;
import java.util.LinkedHashSet;
import java.util.TreeSet;
import java.util.Locale;
import java.util.Map;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@RequiredArgsConstructor
public class NotificationDispatchService {
  private final EmailService emailService;
  private final NotificationRepository notifications;
  private final StudentRepository students;
  private final StudentStandardRepository enrollments;
  private final UserRepository users;
  private final EntityManager entityManager;
  private final TeacherStandardSubjectRepository teacherAssignments;

  @Transactional
  public void dispatch(NotificationEvent event) {
    Set<String> recipients = recipients(event);
    if (recipients.isEmpty()) {
      log.warn("No email recipients for type={} reference={} organization={} mode={}",
          event.type(), event.referenceId(), event.organizationId(), event.recipientMode());
      return;
    }
    int sent = 0;
    for (String recipient : recipients) {
      try {
        emailService.sendHtml(recipient, event.title(), html(event.body()));
        save(event, recipient, true);
        sent++;
      } catch (RuntimeException error) {
        save(event, recipient, false);
        log.error("Email delivery failed for {} type={} reference={} organization={}",
            recipient, event.type(), event.referenceId(), event.organizationId(), error);
      }
    }
    log.info("Email dispatch type={} reference={} organization={} recipients={} sent={} failed={}",
        event.type(), event.referenceId(), event.organizationId(), recipients.size(), sent,
        recipients.size() - sent);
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
          ids = classEnrollments(event, event.standardIds()).stream()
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
          for (var row : classEnrollments(event, event.targetAudience()))
            addStudent(result, row.getStudent(), true);
          addTeachers(result, event, event.targetAudience());
        }
      }
      default -> { }
    }
    if ("STANDARD_STUDENTS".equals(event.recipientMode()))
      addTeachers(result, event, event.standardIds());
    Set<String> normalized = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    result.stream().filter(value -> value != null && !value.isBlank())
        .map(value -> value.trim().toLowerCase(Locale.ROOT)).forEach(normalized::add);
    return normalized;
  }

  private List<StudentStandard> classEnrollments(
      NotificationEvent event, List<Integer> standardIds) {
    return event.academicYearId() == null
        ? enrollments.findAllByOrganization_IdAndStandard_IdIn(event.organizationId(), standardIds)
        : enrollments.findAllByStandard_IdInAndOrganization_IdAndAcademicYear_Id(
            standardIds, event.organizationId(), event.academicYearId());
  }

  private void addTeachers(Set<String> recipients, NotificationEvent event, List<Integer> standards) {
    if (standards.isEmpty()) return;
    teacherAssignments.findNotificationTeachers(
        event.organizationId(), standards, event.academicYearId(), event.subjectId()).stream()
        .map(User::getEmail).forEach(recipients::add);
  }

  private void addStudent(Set<String> result, Student student, boolean includeParent) {
    if (student.getEmail() != null) result.add(student.getEmail());
    if (includeParent) {
      if (student.getParentEmail() != null) result.add(student.getParentEmail());
      if (student.getFatherEmail() != null) result.add(student.getFatherEmail());
      if (student.getMotherEmail() != null) result.add(student.getMotherEmail());
    }
  }

  private void save(NotificationEvent event, String recipient, boolean sent) {
    Notification row = new Notification();
    row.setOrganization(entityManager.getReference(Organization.class, event.organizationId()));
    row.setTitle(event.title());
    row.setBody(event.body());
    row.setType(event.type());
    row.setReferenceId(event.referenceId());
    row.setTargetType("email");
    row.setExtraData(Map.of("recipient_email", recipient, "recipient_mode", event.recipientMode()));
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
