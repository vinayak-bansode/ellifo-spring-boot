package com.ellifo.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.ellifo.backend.entity.*;
import com.ellifo.backend.repository.*;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class NotificationDispatchServiceTest {
  private final EmailService mail = mock(EmailService.class);
  private final NotificationRepository notifications = mock(NotificationRepository.class);
  private final StudentRepository students = mock(StudentRepository.class);
  private final StudentStandardRepository enrollments = mock(StudentStandardRepository.class);
  private final UserRepository users = mock(UserRepository.class);
  private final TeacherStandardSubjectRepository assignments = mock(TeacherStandardSubjectRepository.class);
  private final EntityManager entities = mock(EntityManager.class);
  private NotificationDispatchService service;

  @BeforeEach
  void setup() {
    service = new NotificationDispatchService(mail, notifications, students, enrollments, users, entities, assignments);
    when(entities.getReference(Organization.class, 5)).thenReturn(new Organization());
  }

  @Test
  void classMessagesIncludeAssignedTeachersAndDeduplicateFamilyAddresses() {
    for (String type : List.of("homework", "exam", "exam_result", "study_material")) {
      clearInvocations(mail, notifications);
      Student student = new Student();
      student.setId(11); student.setEmail("child@example.test");
      student.setParentEmail(" TEACHER@example.test ");
      StudentStandard enrollment = new StudentStandard(); enrollment.setStudent(student);
      when(enrollments.findAllByStandard_IdInAndOrganization_IdAndAcademicYear_Id(List.of(13), 5, 7))
          .thenReturn(List.of(enrollment));
      when(students.findAllByOrganization_IdAndIdIn(5, List.of(11))).thenReturn(List.of(student));
      when(assignments.findNotificationTeachers(5, List.of(13), 7, 42))
          .thenReturn(List.of(user("teacher@example.test"), user("class@example.test")));
      service.dispatch(event(type, "STANDARD_STUDENTS", List.of(), List.of(13), List.of()).withSubject(42));
      verify(mail).sendHtml(eq("child@example.test"), anyString(), anyString());
      verify(mail).sendHtml(eq("teacher@example.test"), anyString(), anyString());
      verify(mail).sendHtml(eq("class@example.test"), anyString(), anyString());
      verify(mail, times(3)).sendHtml(anyString(), anyString(), anyString());
    }
  }

  @Test
  void targetedCalendarEntriesIncludeOnlyTeachersOfTargetClassesAndUseEventYear() {
    when(assignments.findNotificationTeachers(5, List.of(13), 7, null))
        .thenReturn(List.of(user("class@example.test")));
    for (String type : List.of("announcement", "holiday", "event", "other")) {
      clearInvocations(mail);
      service.dispatch(event(type, "ALL_ACCESSIBLE", List.of(), List.of(), List.of(13)));
      verify(mail).sendHtml(eq("class@example.test"), anyString(), anyString());
    }
    verify(enrollments, times(4))
        .findAllByStandard_IdInAndOrganization_IdAndAcademicYear_Id(List.of(13), 5, 7);
    verify(users, never()).findAllByOrganization_Id(anyInt());
  }

  @Test
  void schoolWideAnnouncementsIncludeActiveStaffAndFamilies() {
    User inactive = user("inactive@example.test"); inactive.setActive(false);
    when(users.findAllByOrganization_Id(5)).thenReturn(List.of(user("staff@example.test"), inactive));
    Student student = new Student(); student.setParentEmail("family@example.test");
    when(students.findAllByOrganization_IdAndStatusIgnoreCase(5, "ACTIVE")).thenReturn(List.of(student));
    service.dispatch(event("announcement", "ALL_ACCESSIBLE", List.of(), List.of(), List.of()));
    verify(mail).sendHtml(eq("staff@example.test"), anyString(), anyString());
    verify(mail).sendHtml(eq("family@example.test"), anyString(), anyString());
    verify(mail, times(2)).sendHtml(anyString(), anyString(), anyString());
    verifyNoInteractions(assignments);
  }

  @Test
  void absenceMessagesGoOnlyToAbsentStudentAndParentsEvenWhenClassIsProvided() {
    Student absent = new Student();
    absent.setEmail("absent@example.test");
    absent.setParentEmail("guardian@example.test");
    absent.setFatherEmail("father@example.test");
    absent.setMotherEmail("mother@example.test");
    when(students.findAllByOrganization_IdAndIdIn(5, List.of(11))).thenReturn(List.of(absent));
    service.dispatch(event("attendance_absent", "ABSENT", List.of(11), List.of(13), List.of()));
    verify(students).findAllByOrganization_IdAndIdIn(5, List.of(11));
    verify(mail).sendHtml(eq("absent@example.test"), anyString(), anyString());
    verify(mail).sendHtml(eq("guardian@example.test"), anyString(), anyString());
    verify(mail).sendHtml(eq("father@example.test"), anyString(), anyString());
    verify(mail).sendHtml(eq("mother@example.test"), anyString(), anyString());
    verify(mail, times(4)).sendHtml(anyString(), anyString(), anyString());
    verifyNoInteractions(enrollments, assignments, users);
  }

  @Test
  void failedEmailIsAuditedAndDoesNotPreventOtherRecipients() {
    when(assignments.findNotificationTeachers(5, List.of(13), 7, null))
        .thenReturn(List.of(user("a@example.test"), user("b@example.test")));
    doThrow(new IllegalStateException("SMTP unavailable"))
        .when(mail).sendHtml(eq("a@example.test"), anyString(), anyString());
    service.dispatch(event("homework", "STANDARD_STUDENTS", List.of(), List.of(13), List.of()));
    verify(mail).sendHtml(eq("b@example.test"), anyString(), anyString());
    var audit = ArgumentCaptor.forClass(Notification.class);
    verify(notifications, times(2)).save(audit.capture());
    assertThat(audit.getAllValues()).extracting(Notification::getEmailSent).containsExactly(false, true);
    assertThat(audit.getAllValues().get(0).getExtraData()).containsEntry("recipient_email", "a@example.test");
  }

  @Test
  void leaveDecisionsRemainPrivateToSelectedTeacher() {
    when(users.findByIdAndOrganization_Id(12, 5)).thenReturn(java.util.Optional.of(user("teacher@example.test")));
    service.dispatch(event("teacher_leave_approved", "TEACHER", List.of(12), List.of(), List.of()));
    verify(mail).sendHtml(eq("teacher@example.test"), anyString(), anyString());
    verifyNoInteractions(assignments, students, enrollments);
  }

  private NotificationEvent event(String type, String mode, List<Integer> ids,
      List<Integer> classes, List<Integer> audience) {
    return NotificationEvent.of(type, 5, 29, 16, "Published", "Body", mode, ids, classes, audience, 7);
  }

  private User user(String email) {
    User user = new User(); user.setEmail(email); user.setActive(true); return user;
  }
}
