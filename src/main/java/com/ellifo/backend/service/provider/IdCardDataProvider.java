package com.ellifo.backend.service.provider;

import com.ellifo.backend.entity.Standard;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.StandardRepository;
import com.ellifo.backend.repository.StudentStandardRepository;
import com.ellifo.backend.service.CurrentUserService;
import com.ellifo.backend.service.StudentImportExportService;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Prepares the student/school context required by ID card templates. */
@Component
@RequiredArgsConstructor
public class IdCardDataProvider {
  private final CurrentUserService currentUserService;
  private final StandardRepository standards;
  private final StudentStandardRepository enrollments;
  private final StudentImportExportService students;

  public Batch prepareClassIdCardData(Integer userId, Integer standardId, Integer selectedStudentId) {
    User user = currentUserService.requireUser(userId);
    Integer orgId = user.getOrganization() == null ? null : user.getOrganization().getId();
    Standard standard = standards.findByIdAndOrganization_Id(standardId, orgId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Standard not found"));
    Integer yearId = requireAcademicYear();
    if (standard.getAcademicYear() == null || !yearId.equals(standard.getAcademicYear().getId()))
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found in the selected academic year");
    List<Map<String, Object>> rows = students.studentsByStandard(orgId, standardId, yearId).stream()
        .filter(row -> selectedStudentId == null || selectedStudentId.equals(parseInteger(row.get("id"))))
        .map(this::normalizeStudentCardData)
        .toList();
    if (rows.isEmpty())
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No students found in this class");
    return new Batch(user, standard, rows);
  }

  public Batch prepareStudentIdCardData(Integer userId, Integer studentId) {
    User user = currentUserService.requireUser(userId);
    Integer orgId = user.getOrganization() == null ? null : user.getOrganization().getId();
    Integer yearId = requireAcademicYear();
    var enrollment = enrollments.findByStudent_IdAndOrganization_IdAndAcademicYear_Id(studentId, orgId, yearId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student class not found in the selected academic year"));
    Standard standard = enrollment.getStandard();
    List<Map<String, Object>> rows = students
        .studentsByStandard(orgId, standard.getId(), yearId)
        .stream().filter(row -> studentId.equals(parseInteger(row.get("id"))))
        .map(this::normalizeStudentCardData).toList();
    if (rows.isEmpty())
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found");
    return new Batch(user, standard, rows);
  }

  private Integer requireAcademicYear() {
    Integer yearId = currentUserService.academicYearId();
    if (yearId == null)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select an academic year before generating ID cards");
    return yearId;
  }

  private Map<String, Object> normalizeStudentCardData(Map<String, Object> row) {
    Map<String, Object> result = new LinkedHashMap<>(row);
    result.put("name", joinNameParts(row.get("first_name"), row.get("middle_name"), row.get("last_name")));
    result.put("guardian_name", row.get("parent_name"));
    return result;
  }

  private Integer parseInteger(Object value) {
    try {
      return value == null ? null : Integer.valueOf(value.toString());
    } catch (NumberFormatException exception) {
      return null;
    }
  }

  private String joinNameParts(Object... values) {
    return java.util.Arrays.stream(values).filter(java.util.Objects::nonNull).map(Object::toString)
        .map(String::trim).filter(value -> !value.isBlank()).collect(java.util.stream.Collectors.joining(" "));
  }

  public record Batch(User user, Standard standard, List<Map<String, Object>> students) {
  }
}
