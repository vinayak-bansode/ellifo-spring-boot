package com.ellifo.backend.service.provider;

import static org.assertj.core.api.Assertions.assertThat;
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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PreschoolReportDataProviderTest {
  @Mock StudentImportExportService students;
  @Mock OrganizationRepository organizations;
  @Mock UserRepository users;
  @Mock AttendanceRepository attendance;
  @Mock SkillRepository skills;
  @Mock SkillResultRepository results;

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
