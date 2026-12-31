package com.ellifo.backend.service.provider;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.ellifo.backend.entity.*;
import com.ellifo.backend.repository.*;
import com.ellifo.backend.service.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class IdCardDataProviderTest {
  private final CurrentUserService current = mock(CurrentUserService.class);
  private final StandardRepository standards = mock(StandardRepository.class);
  private final StudentStandardRepository enrollments = mock(StudentStandardRepository.class);
  private final StudentImportExportService students = mock(StudentImportExportService.class);
  private final IdCardDataProvider provider = new IdCardDataProvider(current, standards, enrollments, students);

  private Standard setup() {
    Organization org = new Organization(); org.setId(5);
    User user = new User(); user.setId(1); user.setOrganization(org);
    when(current.requireUser(1)).thenReturn(user); when(current.academicYearId()).thenReturn(2026);
    AcademicYear year = new AcademicYear(); year.setId(2026);
    Standard standard = new Standard(); standard.setId(11); standard.setAcademicYear(year);
    return standard;
  }

  @Test void singleCardUsesTheSessionYearEnrollment() {
    Standard standard = setup();
    StudentStandard selected = new StudentStandard(); selected.setStandard(standard);
    when(enrollments.findByStudent_IdAndOrganization_IdAndAcademicYear_Id(9, 5, 2026)).thenReturn(Optional.of(selected));
    when(students.studentsByStandard(5, 11, 2026)).thenReturn(List.of(Map.of("id", 9, "first_name", "Student")));
    assertThat(provider.prepareStudentIdCardData(1, 9).standard().getId()).isEqualTo(11);
    verify(enrollments, never()).findAllByStudent_IdAndOrganization_IdOrderByIdDesc(anyInt(), anyInt());
  }

  @Test void classCardsUseTheSessionYearRoster() {
    Standard standard = setup(); when(standards.findByIdAndOrganization_Id(11, 5)).thenReturn(Optional.of(standard));
    when(students.studentsByStandard(5, 11, 2026)).thenReturn(List.of(Map.of("id", 9)));
    assertThat(provider.prepareClassIdCardData(1, 11, 9).students()).hasSize(1);
    verify(students).studentsByStandard(5, 11, 2026);
  }

  @Test void studentMissingFromSelectedYearDoesNotFallBackToAnotherYear() {
    setup(); when(enrollments.findByStudent_IdAndOrganization_IdAndAcademicYear_Id(9, 5, 2026)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> provider.prepareStudentIdCardData(1, 9)).isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("selected academic year");
    verifyNoInteractions(students);
  }

  @Test void classFromAnotherYearIsRejected() {
    Standard standard = setup(); standard.getAcademicYear().setId(2027);
    when(standards.findByIdAndOrganization_Id(11, 5)).thenReturn(Optional.of(standard));
    assertThatThrownBy(() -> provider.prepareClassIdCardData(1, 11, null)).isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("selected academic year");
    verifyNoInteractions(students);
  }
}
