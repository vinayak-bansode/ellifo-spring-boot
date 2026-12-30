package com.ellifo.backend.service.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.Skill;
import com.ellifo.backend.entity.SkillResult;
import com.ellifo.backend.repository.AttendanceRepository;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.repository.SkillRepository;
import com.ellifo.backend.repository.SkillResultRepository;
import com.ellifo.backend.repository.UserRepository;
import com.ellifo.backend.service.StudentImportExportService;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class PreschoolReportDataProviderTest {
  @Mock StudentImportExportService students;
  @Mock OrganizationRepository organizations;
  @Mock UserRepository users;
  @Mock AttendanceRepository attendance;
  @Mock SkillRepository skills;
  @Mock SkillResultRepository results;

  @Test
  @EnabledIfSystemProperty(named = "pdf.render.test", matches = "true")
  void generatedPdfContainsTheSelectedAssessmentAndRecordedResult() throws Exception {
    stubStudent();
    Skill selected = skill(2, "Language", "Class", 15, null, List.of());
    when(skills.findAllByIdInAndOrganizationIdAndActiveTrueOrderByNameAsc(List.of(2), 7))
        .thenReturn(List.of(selected));
    SkillResult result = new SkillResult(); result.setSkillId(2); result.setValue("Very good");
    result.setData(Map.of("field_1", "Very good", "field_2", "Practice sharing", "field_3", "Great progress"));
    when(results.findAllByOrganizationIdAndAcademicYearIdAndStudentIdAndSkillIdInOrderByCreatedAtDesc(
        7, 11, 21, List.of(2))).thenReturn(List.of(result));
    var report = provider().prepareTemplateData("report-cards/preschool",
        Map.of("standardId", 15, "skillIds", List.of(), "skills", Map.of("StandardSkills", List.of(2))), 21, 7, 11);
    String source = new com.ellifo.backend.service.DocumentTemplateResourceService().readHtml("report-cards/preschool");
    String html = new com.github.jknack.handlebars.Handlebars().compileInline(source).apply(report);
    var renderer = new com.ellifo.backend.component.PdfComponent();
    byte[] pdf;
    try { pdf = renderer.generate(html, Map.of()); }
    finally { renderer.close(); }
    var directory = java.nio.file.Path.of("target", "pdf-verification");
    java.nio.file.Files.createDirectories(directory);
    java.nio.file.Files.write(directory.resolve("preschool-report.pdf"), pdf);
    try (var document = org.apache.pdfbox.Loader.loadPDF(pdf)) {
      assertThat(document.getNumberOfPages()).isEqualTo(1);
      assertThat(new org.apache.pdfbox.text.PDFTextStripper().getText(document))
          .contains("Fixture School", "Test Student", "Language", "Very good", "Practice sharing", "Great progress");
      javax.imageio.ImageIO.write(new org.apache.pdfbox.rendering.PDFRenderer(document).renderImageWithDPI(0, 120),
          "png", directory.resolve("preschool-report.png").toFile());
    }
  }

  @Test
  void embeddedPreschoolSchemaIsValidAndRequiresClassAssessments() throws Exception {
    String source = new com.ellifo.backend.service.DocumentTemplateResourceService().readHtml("report-cards/preschool");
    var schema = new com.fasterxml.jackson.databind.ObjectMapper().readTree(
        source.substring(source.lastIndexOf("<!--") + 4, source.lastIndexOf("-->")));
    assertThat(schema.at("/config/skills/StandardSkills/level").asText()).isEqualTo("class");
    assertThat(schema.at("/config/skills/StandardSkills/required").asBoolean()).isTrue();
  }

  @Test
  void emptyFlatSkillIdsDoNotDiscardSavedGroupedSelections() {
    stubStudent();
    Skill selected = skill(2, "Language", "Class", 15, null, List.of());
    when(skills.findAllByIdInAndOrganizationIdAndActiveTrueOrderByNameAsc(List.of(2), 7))
        .thenReturn(List.of(selected));
    Map<String, Object> report = provider().prepareTemplateData("report-cards/preschool",
        Map.of("standardId", 15, "skillIds", List.of(), "skills", Map.of("StandardSkills", List.of(2))), 21, 7, 11);
    assertThat((List<?>) report.get("subjects")).hasSize(1);
    assertThat(((Map<?, ?>) ((Map<?, ?>) report.get("skills")).get("class")).containsKey("15")).isTrue();
  }

  @Test
  void missingSkillSelectionIsReportedInsteadOfGeneratingEmptyAssessmentTable() {
    stubStudent();
    assertThatThrownBy(() -> provider().prepareTemplateData("report-cards/preschool",
        Map.of("standardId", 15, "skills", Map.of()), 21, 7, 11))
        .isInstanceOf(ResponseStatusException.class).hasMessageContaining("Select at least one preschool assessment");
  }

  @Test
  void unavailableSelectedSkillsAreReportedInsteadOfSilentlyDisappearing() {
    stubStudent();
    assertThatThrownBy(() -> provider().prepareTemplateData("report-cards/preschool",
        Map.of("standardId", 15, "skillIds", List.of(999)), 21, 7, 11))
        .isInstanceOf(ResponseStatusException.class).hasMessageContaining("no longer available");
  }

  @Test
  void supportsTheLegacyProviderNameUsedInTemplateMetadata() {
    assertThat(provider().supportsTemplate("report_card/preschool")).isTrue();
  }

  @Test
  void classBulkGenerationUsesSavedGroupedAssessments() {
    stubStudent();
    when(skills.findAllByIdInAndOrganizationIdAndActiveTrueOrderByNameAsc(List.of(2), 7))
        .thenReturn(List.of(skill(2, "Language", "Class", 15, null, List.of())));
    var service = new com.ellifo.backend.service.ReportDataProviderService(List.of(provider()));
    var reports = service.generateBatch("report-cards/preschool",
        Map.of("standardId", 15, "skills", Map.of("StandardSkills", List.of(2))), List.of(21), 7, 11);
    assertThat(reports).hasSize(1);
    assertThat((List<?>) reports.get(0).get("subjects")).hasSize(1);
    assertThat(reports.get(0)).doesNotContainKey("__providerError");
  }

  @Test
  void bulkJobMarksMissingAssessmentsAsFailureInsteadOfRenderingBlankReport() {
    stubStudent();
    var service = new com.ellifo.backend.service.ReportDataProviderService(List.of(provider()));
    var reports = service.generateBatch("report-cards/preschool",
        Map.of("standardId", 15), List.of(21), 7, 11);
    assertThat(reports.get(0).get("__providerError").toString()).contains("Select at least one preschool assessment");
    assertThat(reports.get(0)).doesNotContainKey("subjects");
  }

  private PreschoolReportDataProvider provider() {
    return new PreschoolReportDataProvider(students, organizations, users, attendance, skills, results);
  }

  private void stubStudent() {
    Organization school = new Organization(); school.setId(7); school.setName("Fixture School");
    when(organizations.findById(7)).thenReturn(Optional.of(school));
    when(students.studentsByStandard(7, 15, 11)).thenReturn(List.of(Map.of(
        "id", 21, "first_name", "Test", "last_name", "Student", "class_name", "Preschool",
        "section_name", "A", "academic_year_name", "2026-2027")));
  }

  @Test
  void keepsSelectedSchoolClassAndSubjectSkillsAndMapsConfiguredResultFields() {
    int organizationId = 7;
    int yearId = 11;
    int standardId = 15;
    int studentId = 21;

    Organization school = new Organization();
    school.setId(organizationId);
    school.setName("Fixture School");
    when(organizations.findById(organizationId)).thenReturn(Optional.of(school));
    when(students.studentsByStandard(organizationId, standardId, yearId)).thenReturn(List.of(Map.of(
        "id", studentId,
        "first_name", "Test",
        "last_name", "Student",
        "class_name", "Preschool",
        "section_name", "A",
        "academic_year_name", "2026-2027")));

    Skill schoolSkill = skill(1, "Participation", "School", null, null,
        List.of(Map.of("key", "rating"), Map.of("key", "nextStep"), Map.of("key", "teacherNote")));
    Skill classSkill = skill(2, "Language", "Class", standardId, null, List.of());
    Skill subjectSkill = skill(3, "Counting", "Subject", null, 45, List.of());
    when(skills.findAllByIdInAndOrganizationIdAndActiveTrueOrderByNameAsc(List.of(1, 2, 3), organizationId))
        .thenReturn(List.of(schoolSkill, classSkill, subjectSkill));

    SkillResult result = new SkillResult();
    result.setOrganizationId(organizationId);
    result.setAcademicYearId(yearId);
    result.setStudentId(studentId);
    result.setSkillId(1);
    result.setValue("Developing");
    result.setData(Map.of("rating", "Very good", "nextStep", "Practice sharing", "teacherNote", "Great progress"));
    when(results.findAllByOrganizationIdAndAcademicYearIdAndStudentIdAndSkillIdInOrderByCreatedAtDesc(
        organizationId, yearId, studentId, List.of(1, 2, 3))).thenReturn(List.of(result));

    PreschoolReportDataProvider provider = new PreschoolReportDataProvider(
        students, organizations, users, attendance, skills, results);
    Map<String, Object> report = provider.prepareTemplateData(
        "report-cards/preschool", Map.of("standardId", standardId, "skillIds", List.of(1, 2, 3)),
        studentId, organizationId, yearId);

    List<Map<String, Object>> subjects = (List<Map<String, Object>>) report.get("subjects");
    assertThat(subjects).extracting(row -> row.get("name"))
        .containsExactly("Participation", "Language", "Counting");
    assertThat(subjects.get(0)).containsEntry("grade", "Very good")
        .containsEntry("improve", "Practice sharing")
        .containsEntry("comment", "Great progress");
  }

  private Skill skill(Integer id, String name, String level, Integer standardId, Integer subjectId,
      List<Map<String, Object>> options) {
    Skill skill = new Skill();
    skill.setId(id);
    skill.setOrganizationId(7);
    skill.setName(name);
    skill.setLevel(com.ellifo.backend.constants.SkillLevel.valueOf(level));
    skill.setStandardId(standardId);
    skill.setSubjectId(subjectId);
    skill.setOptions(options);
    skill.setActive(true);
    return skill;
  }
}
