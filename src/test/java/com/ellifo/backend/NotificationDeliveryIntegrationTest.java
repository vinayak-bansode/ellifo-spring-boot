package com.ellifo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import com.ellifo.backend.entity.*;
import com.ellifo.backend.repository.*;
import com.ellifo.backend.service.*;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class NotificationDeliveryIntegrationTest {
  @Autowired OrganizationRepository organizations;
  @Autowired AcademicYearRepository years;
  @Autowired StandardRepository standards;
  @Autowired SubjectRepository subjects;
  @Autowired UserRepository users;
  @Autowired TeacherStandardSubjectRepository assignments;
  @Autowired NotificationEventPublisher publisher;
  @Autowired PlatformTransactionManager transactionManager;
  @MockitoBean NotificationDispatchService dispatch;
  @MockitoBean org.springframework.mail.javamail.JavaMailSender mailSender;

  @Test
  void teacherRecipientsRespectSchoolClassSubjectYearAndActiveStatus() {
    Organization school = school();
    Organization otherSchool = school();
    AcademicYear year = year(school, "2026-2027");
    AcademicYear oldYear = year(school, "2025-2026");
    Standard classroom = classroom(school, year);
    Standard otherClass = classroom(school, year);
    Subject subject = subject(school, classroom);
    Subject otherSubject = subject(school, classroom);
    User classTeacher = user(school, true);
    User subjectTeacher = user(school, true);
    User unscopedYearTeacher = user(school, true);
    User otherSubjectTeacher = user(school, true);
    assignment(school, classTeacher, classroom, otherSubject, year, true);
    assignment(school, subjectTeacher, classroom, subject, year, false);
    assignment(school, subjectTeacher, classroom, subject, year, false);
    assignment(school, unscopedYearTeacher, classroom, subject, null, false);
    assignment(school, otherSubjectTeacher, classroom, otherSubject, year, false);
    assignment(school, user(school, false), classroom, subject, year, false);
    assignment(school, user(school, true), classroom, subject, oldYear, false);
    assignment(school, user(school, true), otherClass, subject, year, false);
    assignment(school, user(otherSchool, true), classroom, subject, year, false);
    assignment(otherSchool, user(school, true), classroom, subject, year, false);

    assertThat(assignments.findNotificationTeachers(school.getId(), List.of(classroom.getId()),
        year.getId(), subject.getId())).extracting(User::getId)
        .containsExactlyInAnyOrder(classTeacher.getId(), subjectTeacher.getId(), unscopedYearTeacher.getId());
    assertThat(assignments.findNotificationTeachers(school.getId(), List.of(classroom.getId()),
        year.getId(), null)).extracting(User::getId).containsExactlyInAnyOrder(
            classTeacher.getId(), subjectTeacher.getId(), unscopedYearTeacher.getId(), otherSubjectTeacher.getId());
  }

  @Test
  void notificationIsDispatchedOnlyAfterSuccessfulCommit() {
    NotificationEvent event = event("committed");
    new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
      publisher.publish(event);
      verifyNoInteractions(dispatch);
    });
    verify(dispatch, timeout(5000)).dispatch(event);
  }

  @Test
  void rolledBackPublishDoesNotDispatchEmail() {
    NotificationEvent event = event("rolled-back");
    new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
      publisher.publish(event);
      status.setRollbackOnly();
    });
    verify(dispatch, after(300).never()).dispatch(any());
  }

  private NotificationEvent event(String title) {
    return NotificationEvent.of("homework", 5, 29, 16, title, "Body",
        "STANDARD_STUDENTS", List.of(), List.of(13), List.of(), 7);
  }

  private Organization school() {
    Organization school = new Organization(); school.setName("Notification School");
    school.setSlug(UUID.randomUUID().toString().substring(0, 6));
    return organizations.saveAndFlush(school);
  }

  private AcademicYear year(Organization school, String name) {
    AcademicYear year = new AcademicYear(); year.setOrganization(school); year.setName(name);
    year.setStartDate(LocalDate.of(2026, 4, 1)); year.setEndDate(LocalDate.of(2027, 3, 31));
    return years.saveAndFlush(year);
  }

  private Standard classroom(Organization school, AcademicYear year) {
    Standard classroom = new Standard(); classroom.setOrganization(school);
    classroom.setAcademicYear(year); classroom.setClassName("Class " + UUID.randomUUID().toString().substring(0, 6));
    return standards.saveAndFlush(classroom);
  }

  private Subject subject(Organization school, Standard classroom) {
    Subject subject = new Subject(); subject.setName("Subject");
    subject.setOrganization(school); subject.setStandard(classroom);
    return subjects.saveAndFlush(subject);
  }

  private User user(Organization school, boolean active) {
    User user = new User(); user.setOrganization(school); user.setFirstName("Teacher");
    user.setLastName("Fixture"); user.setEmail(UUID.randomUUID() + "@example.test");
    user.setPassword("unused-test-fixture"); user.setActive(active); user.setRole("TEACHER");
    return users.saveAndFlush(user);
  }

  private void assignment(Organization school, User user, Standard classroom,
      Subject subject, AcademicYear year, boolean classTeacher) {
    TeacherStandardSubject assignment = new TeacherStandardSubject();
    assignment.setOrganization(school); assignment.setUser(user); assignment.setStandard(classroom);
    assignment.setSubject(subject); assignment.setAcademicYear(year); assignment.setClassTeacher(classTeacher);
    assignment.setType(classTeacher ? "CLASS_TEACHER" : "SUBJECT_TEACHER");
    assignments.saveAndFlush(assignment);
  }
}
