package com.ellifo.backend.service.provider;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.ellifo.backend.component.PdfComponent;
import com.ellifo.backend.constants.ExamType;
import com.ellifo.backend.entity.*;
import com.ellifo.backend.repository.*;
import com.ellifo.backend.service.*;
import java.math.BigDecimal;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

class ExamReportDataProviderTest {
  private Map<String, Object> report(String design) {
    var students = mock(StudentImportExportService.class);
    var organizations = mock(OrganizationRepository.class);
    var users = mock(UserRepository.class);
    var attendance = mock(AttendanceRepository.class);
    var exams = mock(ExamRepository.class);
    var results = mock(ExamResultRepository.class);
    var subjects = mock(SubjectRepository.class);
    Organization school = new Organization(); school.setId(7); school.setName("Fixture School");
    when(organizations.findById(7)).thenReturn(Optional.of(school));
    when(students.studentsByStandard(7, 15, 11)).thenReturn(List.of(Map.of(
        "id", 21, "first_name", "Test", "last_name", "Student", "class_name", "XI", "section", "A")));
    Exam exam = new Exam(); exam.setId(4); exam.setStandardId(15); exam.setSubjectId(8);
    exam.setTitle("English PT1"); exam.setExamType(ExamType.UNIT_TEST);
    ExamResult marks = new ExamResult(); marks.setExamId(4); marks.setMarks(new BigDecimal("84")); marks.setMaxMarks(new BigDecimal("100"));
    Subject subject = new Subject(); subject.setId(8); subject.setName("English"); subject.setCode("ENG");
    when(exams.findAllByOrganizationIdAndAcademicYearIdAndIdIn(7, 11, List.of(4))).thenReturn(List.of(exam));
    when(results.findAllForStudent(List.of(4), 7, 11, 21)).thenReturn(List.of(marks));
    when(subjects.findAllByOrganization_IdAndIdIn(7, List.of(8))).thenReturn(List.of(subject));
    when(results.countStudents(List.of(4), 7, 11)).thenReturn(1L);
    when(results.totalForStudent(List.of(4), 7, 11, 21)).thenReturn(new BigDecimal("84"));
    TemplateDataProvider provider = design.equals("class-xi")
        ? new ClassXiReportDataProvider(students, organizations, users, attendance, new CbseXiGradePolicy(), exams, results, subjects, mock(SkillRepository.class), mock(SkillResultRepository.class))
        : new Standard2026ReportDataProvider(students, organizations, users, attendance, new StandardGradePolicy(), exams, results, subjects);
    // Production injects an ordered provider list. The general provider has
    // @Order(1000), so it precedes the unordered school-specific providers.
    try (var context = new org.springframework.context.annotation.AnnotationConfigApplicationContext()) {
      context.registerBean("generalDocuments", TemplateDataProvider.class,
          () -> new GeneralDocumentDataProvider(students, organizations, users, attendance));
      context.registerBean("reportDesign", TemplateDataProvider.class, () -> provider);
      context.registerBean(ReportDataProviderService.class);
      context.refresh();
      assertThat(context.getBeanProvider(TemplateDataProvider.class).orderedStream().findFirst().orElseThrow())
          .isInstanceOf(GeneralDocumentDataProvider.class);
      var service = context.getBean(ReportDataProviderService.class);
      var config = Map.<String, Object>of("standardId", 15, "examIds", List.of(), "exams", Map.of("pt1", List.of(4)));
      var batch = service.generateBatch("report-cards/" + design, config, List.of(21), 7, 11);
      assertThat(batch.get(0)).containsKey("subjects").doesNotContainKey("__providerError");
      return service.generate("report-cards/" + design, config, 21, 7, 11);
    }
  }

  @Test void groupedSelectionsProduceMarksInBothReportDesigns() throws Exception {
    for (String design : List.of("class-xi", "2026-1")) {
      var data = report(design);
      assertThat((List<?>) data.get("subjects")).hasSize(1);
      assertThat(((Map<?, ?>) data.get("student")).get("classDiv")).isEqualTo("XI A");
      String html = new com.github.jknack.handlebars.Handlebars().compileInline(
          new DocumentTemplateResourceService().readHtml("report-cards/" + design)).apply(data);
      assertThat(html).contains("Test Student", "English", "84.0");
    }
  }

  @Test void classXiEmbeddedConfigurationIsValidJson() throws Exception {
    String source = new DocumentTemplateResourceService().readHtml("report-cards/class-xi");
    var schema = new com.fasterxml.jackson.databind.ObjectMapper().readTree(
        source.substring(source.lastIndexOf("<!--") + 4, source.lastIndexOf("-->")));
    assertThat(schema.at("/config/exams/pt1/type").asText()).isEqualTo("exam");
    assertThat(schema.at("/config/skills/activities/type").asText()).isEqualTo("skill");
  }

  @Test @EnabledIfSystemProperty(named = "pdf.render.test", matches = "true")
  void renderedPdfsContainStudentAndRecordedMarks() throws Exception {
    Path directory = Path.of("target", "pdf-verification"); Files.createDirectories(directory);
    PdfComponent renderer = new PdfComponent();
    try {
      for (String design : List.of("class-xi", "2026-1")) {
        String html = new com.github.jknack.handlebars.Handlebars().compileInline(
            new DocumentTemplateResourceService().readHtml("report-cards/" + design)).apply(report(design));
        byte[] pdf = renderer.generate(html, Map.of());
        Files.write(directory.resolve(design + "-report.pdf"), pdf);
        try (var document = org.apache.pdfbox.Loader.loadPDF(pdf)) {
          assertThat(document.getNumberOfPages()).isGreaterThan(0);
          assertThat(new org.apache.pdfbox.text.PDFTextStripper().getText(document))
              .contains("Fixture School", "Test Student", "English", "84");
          javax.imageio.ImageIO.write(new org.apache.pdfbox.rendering.PDFRenderer(document).renderImageWithDPI(0, 120),
              "png", directory.resolve(design + "-report.png").toFile());
        }
      }
    } finally { renderer.close(); }
  }
}
