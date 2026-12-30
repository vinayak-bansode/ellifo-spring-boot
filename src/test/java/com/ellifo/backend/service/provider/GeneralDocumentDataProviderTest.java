package com.ellifo.backend.service.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.ellifo.backend.repository.AttendanceRepository;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.repository.UserRepository;
import com.ellifo.backend.service.StudentImportExportService;
import org.junit.jupiter.api.Test;

class GeneralDocumentDataProviderTest {
  private final GeneralDocumentDataProvider provider = new GeneralDocumentDataProvider(
      mock(StudentImportExportService.class), mock(OrganizationRepository.class),
      mock(UserRepository.class), mock(AttendanceRepository.class));

  @Test void reportCardsMustUseTheirSchoolSpecificProvider() {
    for (String name : new String[] {"report-cards/class-xi", "report-cards/2026-1",
        "report-cards/preschool", "report_card/preschool", "REPORT_CARD/class-xi"})
      assertThat(provider.supportsTemplate(name)).as(name).isFalse();
    assertThat(provider.supportsTemplate(null)).isFalse();
    assertThat(provider.supportsTemplate("unknown/design")).isFalse();
  }

  @Test void generalStudentDocumentsKeepTheirProvider() {
    for (String name : new String[] {"id_card/school_id_card", "lc/lc_1", "BF/bf_1",
        "certificate/certificate", "certificates/certificate2", "student-id-card"})
      assertThat(provider.supportsTemplate(name)).as(name).isTrue();
  }
}
