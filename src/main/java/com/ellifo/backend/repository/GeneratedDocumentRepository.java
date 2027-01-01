package com.ellifo.backend.repository;

import com.ellifo.backend.constants.GeneratedDocumentStatus;
import com.ellifo.backend.entity.GeneratedDocument;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GeneratedDocumentRepository extends JpaRepository<GeneratedDocument, Integer> {
  List<GeneratedDocument> findAllByOrganizationIdOrderByCreatedAtDesc(Integer organizationId);
  List<GeneratedDocument> findAllByOrganizationIdAndIdIn(Integer organizationId, List<Integer> ids);

  List<GeneratedDocument> findAllByOrganizationIdAndTemplateTypeOrderByCreatedAtDesc(
      Integer organizationId, String templateType);

  List<GeneratedDocument> findAllByOrganizationIdAndTemplateId(
      Integer organizationId, Integer templateId);

  List<GeneratedDocument> findAllByOrganizationIdAndBulkRequestIdOrderByCreatedAt(
      Integer organizationId, String bulkRequestId);

  Optional<GeneratedDocument> findByIdAndOrganizationId(Integer id, Integer organizationId);

  List<GeneratedDocument> findAllByOrganizationIdAndAcademicYearIdAndTemplateId(
      Integer organizationId, Integer academicYearId, Integer templateId);

  List<GeneratedDocument> findAllByOrganizationIdAndTemplateIdAndTemplateType(
      Integer organizationId, Integer templateId, String templateType);

  List<GeneratedDocument> findAllByOrganizationIdAndAcademicYearIdAndTemplateType(
      Integer organizationId, Integer academicYearId, String templateType);

  long countByOrganizationId(Integer organizationId);
  long countByTemplateId(Integer templateId);

  long countByOrganizationIdAndStatus(Integer organizationId, GeneratedDocumentStatus status);

  long countByOrganizationIdAndStatusIn(Integer organizationId, List<GeneratedDocumentStatus> statuses);

  long countByOrganizationIdAndIdAndPublishedTrue(Integer organizationId, Integer id);

  int deleteByOrganizationIdAndIdInAndPublishedFalse(Integer organizationId, List<Integer> ids);

  int deleteByOrganizationIdAndTemplateId(Integer organizationId, Integer templateId);
}
