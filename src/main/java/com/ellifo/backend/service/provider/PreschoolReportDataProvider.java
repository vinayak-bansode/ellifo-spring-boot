package com.ellifo.backend.service.provider;

import com.ellifo.backend.service.TemplateDataProvider;
import com.ellifo.backend.entity.Skill;
import com.ellifo.backend.entity.SkillResult;
import com.ellifo.backend.repository.SkillRepository;
import com.ellifo.backend.repository.SkillResultRepository;
import com.ellifo.backend.repository.AttendanceRepository;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.repository.UserRepository;
import com.ellifo.backend.service.StudentImportExportService;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Preschool report cards: skill assessments and configured school/class skill
 * groups.
 */
@Component
public class PreschoolReportDataProvider extends AbstractReportDataProvider implements TemplateDataProvider {
  private final SkillRepository skillRepository;
  private final SkillResultRepository skillResultRepository;

  public PreschoolReportDataProvider(
      StudentImportExportService studentService,
      OrganizationRepository organizationRepository,
      UserRepository userRepository,
      AttendanceRepository attendanceRepository,
      SkillRepository skillRepository,
      SkillResultRepository skillResultRepository) {
    super(studentService, organizationRepository, userRepository, attendanceRepository);
    this.skillRepository = skillRepository;
    this.skillResultRepository = skillResultRepository;
  }

  @Override
  public boolean supportsTemplate(String key) {
    return key.contains("report-cards/preschool");
  }

  @Override
  @org.springframework.transaction.annotation.Transactional(readOnly = true)
  public Map<String, Object> prepareTemplateData(String name, Map<String, Object> config,
      Integer studentId, Integer organizationId, Integer yearId) {
    Map<String, Object> data = prepareCommon(config, studentId, organizationId, yearId);
    Integer standardId = parseInteger(config.getOrDefault("standardId",
        config.getOrDefault("standard_id", config.getOrDefault("classId", config.get("class_id")))));
    Map<String, Object> skillData = buildPreschoolSkillData(config, studentId, organizationId, yearId);
    List<Map<String, Object>> selected = buildClassSkillRows(skillData, standardId);
    data.put("skills", skillData);
    data.put("skillResults", skillData);
    data.put("standardSkills", selected);
    List<Map<String, Object>> subjects = new ArrayList<>();
    for (Map<String, Object> skill : selected) {
      Map<?, ?> values = skill.get("data") instanceof Map<?, ?> row ? row : Map.of();
      List<?> options = skill.get("options") instanceof List<?> configured ? configured : List.of();
      Map<String, Object> subject = new LinkedHashMap<>();
      subject.put("name", skill.get("name"));
      subject.put("grade", resolveValueOrFallback(values, optionKey(options, 0, "field_1"), skill.get("result")));
      subject.put("improve", resolveValueOrFallback(values, optionKey(options, 1, "field_2"), "-"));
      subject.put("comment", resolveValueOrFallback(values, optionKey(options, 2, "field_3"),
          skill.getOrDefault("comment", "-")));
      subjects.add(subject);
    }
    data.put("subjects", subjects);
    return data;
  }

  private Integer parseInteger(Object value) {
    try {
      return value == null ? null : Integer.valueOf(value.toString());
    } catch (NumberFormatException e) {
      return null;
    }
  }

  private Object resolveValueOrFallback(Map<?, ?> map, String key, Object fallback) {
    Object value = map.get(key);
    if (value == null && !key.startsWith("field_")) {
      value = map.get(key.replaceAll("[^A-Za-z0-9]", ""));
    }
    return value == null ? fallback : value;
  }

  private String optionKey(List<?> options, int index, String fallback) {
    if (index >= options.size() || !(options.get(index) instanceof Map<?, ?> option)) return fallback;
    Object key = option.get("key");
    return key == null || key.toString().isBlank() ? fallback : key.toString();
  }

  private Map<String, Object> buildPreschoolSkillData(Map<String, Object> config, Integer student, Integer org, Integer year) {
    List<Integer> ids = extractIds(firstConfiguredValue(config, "skillIds", "skillIdsList", "skills"));
    if (ids.isEmpty())
      return Map.of("school", List.of(), "class", Map.of(), "subject", Map.of());
    List<Skill> rows = skillRepository.findAllByIdInAndOrganizationIdAndActiveTrueOrderByNameAsc(ids, org);
    List<SkillResult> results = skillResultRepository
        .findAllByOrganizationIdAndAcademicYearIdAndStudentIdAndSkillIdInOrderByCreatedAtDesc(org, year, student, ids);
    Map<Integer, List<SkillResult>> grouped = new HashMap<>();
    results.forEach(r -> grouped.computeIfAbsent(r.getSkillId(), k -> new ArrayList<>()).add(r));
    List<Map<String, Object>> school = new ArrayList<>();
    Map<String, List<Map<String, Object>>> classes = new LinkedHashMap<>(), subjects = new LinkedHashMap<>();
    for (Skill skill : rows) {
      List<SkillResult> matches = grouped.getOrDefault(skill.getId(), List.of());
      SkillResult latest = matches.isEmpty() ? null : matches.get(0);
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("id", skill.getId());
      row.put("name", skill.getName());
      row.put("level", skill.getLevel());
      row.put("subjectId", skill.getSubjectId());
      row.put("standardId", skill.getStandardId());
      row.put("options", skill.getOptions());
      row.put("data", latest == null ? null : latest.getData());
      row.put("result", latest == null ? "-"
          : latest.getData() != null ? latest.getData().getOrDefault("grade", latest.getValue()) : latest.getValue());
      row.put("resultTerm", latest == null ? null : latest.getTerm());
      row.put("comment", latest == null ? "-" : latest.getComment());
      if ("Subject".equals(skill.getLevel()) && skill.getSubjectId() != null)
        subjects.computeIfAbsent(skill.getSubjectId().toString(), k -> new ArrayList<>()).add(row);
      else if ("Class".equals(skill.getLevel()) && skill.getStandardId() != null)
        classes.computeIfAbsent(skill.getStandardId().toString(), k -> new ArrayList<>()).add(row);
      else
        school.add(row);
    }
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("school", school);
    result.put("class", classes);
    result.put("subject", subjects);
    return result;
  }

  private List<Integer> extractIds(Object raw) {
    List<Integer> found = new ArrayList<>();
    if (raw instanceof Map<?, ?> map) {
      if (map.get("id") != null)
        found.addAll(extractIds(map.get("id")));
      else
        map.values().forEach(v -> found.addAll(extractIds(v)));
    } else if (raw instanceof Iterable<?> values)
      values.forEach(v -> found.addAll(extractIds(v)));
    else {
      Integer id = parseInteger(raw);
      if (id != null)
        found.add(id);
    }
    return found.stream().distinct().toList();
  }

  private Object firstConfiguredValue(Map<String, Object> map, String... keys) {
    for (String key : keys)
      if (map.get(key) != null)
        return map.get(key);
    return null;
  }

  private List<Map<String, Object>> buildClassSkillRows(Map<String, Object> skills, Integer standard) {
    List<Map<String, Object>> selected = new ArrayList<>();
    Map<Integer, Map<String, Object>> unique = new LinkedHashMap<>();

    // The configured skill IDs already represent the user's selection. Keep all
    // selected scopes (school, class and subject); the previous class-only path
    // silently dropped subject skills and school skills whenever class skills existed.
    addSkillRows(unique, skills.get("school"));
    Object classRows = ((Map<?, ?>) skills.get("class")).get(standard == null ? "" : standard.toString());
    addSkillRows(unique, classRows);
    Object subjectRows = skills.get("subject");
    if (subjectRows instanceof Map<?, ?> bySubject) bySubject.values().forEach(rows -> addSkillRows(unique, rows));
    selected.addAll(unique.values());
    return selected;
  }

  private void addSkillRows(Map<Integer, Map<String, Object>> target, Object rows) {
    if (!(rows instanceof Iterable<?> iterable)) return;
    for (Object row : iterable) {
      if (row instanceof Map<?, ?> map && map.get("id") instanceof Number id) {
        @SuppressWarnings("unchecked")
        Map<String, Object> skill = (Map<String, Object>) map;
        target.putIfAbsent(id.intValue(), skill);
      }
    }
  }
}
