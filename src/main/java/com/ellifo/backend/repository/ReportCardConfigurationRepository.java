package com.ellifo.backend.repository;

import com.ellifo.backend.entity.ReportCardConfiguration;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportCardConfigurationRepository
    extends JpaRepository<ReportCardConfiguration, Integer> {
  List<ReportCardConfiguration> findAllByOrganizationId(Integer organizationId);

  Optional<ReportCardConfiguration> findByIdAndOrganizationId(Integer id, Integer organizationId);

  Optional<ReportCardConfiguration> findByOrganizationIdAndAcademicYearIdAndTemplateIdAndStandardId(
      Integer organizationId, Integer academicYearId, Integer templateId, Integer standardId);

  List<ReportCardConfiguration> findAllByOrganizationIdAndAcademicYearIdOrderByUpdatedAtDesc(
      Integer organizationId, Integer academicYearId);
}
