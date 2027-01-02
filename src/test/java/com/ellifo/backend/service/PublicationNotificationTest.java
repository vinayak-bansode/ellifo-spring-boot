package com.ellifo.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.ellifo.backend.constants.*;
import com.ellifo.backend.dto.ExamRequestDto;
import com.ellifo.backend.entity.*;
import com.ellifo.backend.repository.*;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class PublicationNotificationTest {
  @Test
  void publishingExamResultsEmitsOneSubjectScopedEventAndEditingActiveExamDoesNotResend() {
    var repository = mock(ExamRepository.class);
    var current = mock(CurrentUserService.class);
    var events = mock(NotificationEventPublisher.class);
    var service = new ExamService(repository, mock(ExamResultRepository.class), current,
        mock(AcademicYearRepository.class), mock(StandardRepository.class), mock(SubjectRepository.class),
        mock(StudentRepository.class), mock(StudentStandardRepository.class), mock(StandardService.class),
        mock(com.ellifo.backend.security.PermissionEvaluator.class), events);
    when(current.organizationId()).thenReturn(5); when(current.userId()).thenReturn(29);
    when(current.role()).thenReturn("ADMIN");
    var exam = new Exam(); exam.setId(16); exam.setOrganizationId(5); exam.setAcademicYearId(7);
    exam.setStandardId(13); exam.setSubjectId(42); exam.setTitle("Math");
    exam.setStatus(ExamStatus.ACTIVE); exam.setResultStatus(ExamResultStatus.DRAFT);
    when(repository.findByIdAndOrganizationId(16, 5)).thenReturn(Optional.of(exam));
    when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    service.update(16, new ExamRequestDto(null, null, null, "Renamed Math", null,
        null, null, null, null, null, null, ExamStatus.ACTIVE));
    verifyNoInteractions(events);
    service.publish(16);
    service.publish(16);
    var event = ArgumentCaptor.forClass(NotificationEvent.class);
    verify(events).publish(event.capture());
    assertThat(event.getValue().type()).isEqualTo("exam_result");
    assertThat(event.getValue().standardIds()).containsExactly(13);
    assertThat(event.getValue().subjectId()).isEqualTo(42);
    assertThat(event.getValue().academicYearId()).isEqualTo(7);
  }

  @Test
  void calendarPublicationNotifiesForEveryTypeOncePerTransition() {
    for (var type : AcademicPlannerType.values()) {
      var repository = mock(AcademicPlannerRepository.class);
      var current = mock(CurrentUserService.class);
      var events = mock(NotificationEventPublisher.class);
      var service = new AcademicPlannerService(repository, current, mock(AccessibleDataService.class),
          mock(EntityManager.class), new com.fasterxml.jackson.databind.ObjectMapper(), events);
      when(current.organizationId()).thenReturn(5); when(current.userId()).thenReturn(29);
      var school = new Organization(); school.setId(5);
      var year = new AcademicYear(); year.setId(7);
      var planner = new AcademicPlanner(); planner.setId(16); planner.setOrganization(school);
      planner.setAcademicYear(year); planner.setType(type); planner.setTitle("Calendar entry");
      planner.setTargetAudience(List.of(13)); planner.setStatus(AcademicPlannerStatus.Draft);
      when(repository.findScoped(5, 16)).thenReturn(Optional.of(planner));
      when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
      service.changeStatus(16, AcademicPlannerStatus.Published);
      service.changeStatus(16, AcademicPlannerStatus.Published);
      var event = ArgumentCaptor.forClass(NotificationEvent.class);
      verify(events).publish(event.capture());
      assertThat(event.getValue().type()).isEqualTo(type.name().toLowerCase(java.util.Locale.ROOT));
      assertThat(event.getValue().targetAudience()).containsExactly(13);
      assertThat(event.getValue().academicYearId()).isEqualTo(7);
    }
  }
}
