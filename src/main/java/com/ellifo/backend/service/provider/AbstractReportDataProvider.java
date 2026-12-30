package com.ellifo.backend.service.provider;

import com.ellifo.backend.service.StudentImportExportService;
import com.ellifo.backend.entity.Attendance;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.repository.AttendanceRepository;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.repository.UserRepository;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.List;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Shared school, student and signature context used by document providers. */
@RequiredArgsConstructor
public abstract class AbstractReportDataProvider {
  protected final StudentImportExportService studentService;
  protected final OrganizationRepository organizationRepository;
  protected final UserRepository userRepository;
  protected final AttendanceRepository attendanceRepository;
  private final ThreadLocal<BatchContext> batchContext = new ThreadLocal<>();

  /** Runs this template's per-student shaping with common organization data loaded once. */
  public List<Map<String, Object>> prepareBatch(
      String templateName,
      Map<String, Object> config,
      List<Integer> studentIds,
      Integer organizationId,
      Integer yearId,
      IntFunction<Map<String, Object>> studentDataPreparer) {
    Integer standardId = parseInteger(firstConfiguredValue(
        config, "standardId", "standard_id", "classId", "class_id"));
    Map<Integer, Map<String, Object>> students = studentService
        .studentsByStandard(organizationId, standardId, yearId).stream()
        .filter(student -> student.get("id") instanceof Number)
        .collect(Collectors.toMap(student -> ((Number) student.get("id")).intValue(),
            student -> student, (first, ignored) -> first));
    Map<String, Object> schoolData = school(organizationId);
    Map<String, Object> signatureData = signatures(config, organizationId);
    Map<Integer, String> attendanceByStudent = batchAttendance(config, organizationId, studentIds);
    batchContext.set(new BatchContext(students, schoolData, signatureData, attendanceByStudent));
    try {
      return studentIds.stream().map(studentDataPreparer::apply).toList();
    } finally {
      batchContext.remove();
    }
  }

  @Transactional(readOnly = true)
  protected Map<String, Object> prepareCommon(
      Map<String, Object> config, Integer studentId, Integer organizationId, Integer yearId) {
    Integer standardId = parseInteger(firstConfiguredValue(config, "standardId", "standard_id", "classId", "class_id"));
    BatchContext shared = batchContext.get();
    Map<String, Object> student = shared == null
        ? studentService.studentsByStandard(organizationId, standardId, yearId).stream()
            .filter(row -> studentId.equals(parseInteger(row.get("id"))))
            .findFirst()
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Student not found in the selected class/year"))
        : shared.students().get(studentId);
    if (student == null)
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found in the selected class/year");

    Map<String, Object> output = new LinkedHashMap<>(config);
    output.put("school", shared == null ? school(organizationId) : shared.school());
    Map<String, Object> studentData = new LinkedHashMap<>(student);
    studentData.put("name", joinReportFields(student.get("first_name"), student.get("middle_name"), student.get("last_name")));
    studentData.put("rollNo", student.get("roll_number"));
    studentData.put("classDiv", joinReportFields(student.get("class_name"), firstConfiguredValue(student, "section_name", "section")));
    studentData.put("classSection", joinReportFields(student.get("class_name"), firstConfiguredValue(student, "section_name", "section")));
    studentData.put("class", student.get("class_name"));
    studentData.put("registration_number", firstConfiguredValue(student, "registration_number", "admission_number"));

    LocalDate from = parseDate(firstConfiguredValue(config, "fromDate", "startDate"));
    LocalDate to = parseDate(firstConfiguredValue(config, "toDate", "endDate"));
    String attendance = String.valueOf(student.getOrDefault("attendance_percentage", "N/A"));
    if (from != null && to != null) {
      if (shared == null) {
        var rows = attendanceRepository.findAllByOrganization_IdAndStudent_IdAndAttendanceDateBetween(
            organizationId, studentId, from, to);
        if (!rows.isEmpty()) {
          long present = rows.stream().filter(Attendance::isPresent).count();
          attendance = present + "/" + rows.size();
        }
      } else if (shared.attendance().containsKey(studentId)) {
        attendance = shared.attendance().get(studentId);
      }
    }
    studentData.put("attendance", attendance);
    output.put("student", studentData);

    Map<String, Object> report = new LinkedHashMap<>();
    report.put("academicYear", student.getOrDefault("academic_year_name", "N/A"));
    report.put("generatedDate", LocalDate.now().format(
        DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)));
    output.put("report", report);
    output.put("signatures", shared == null ? signatures(config, organizationId) : shared.signatures());
    return output;
  }

  private Map<Integer, String> batchAttendance(
      Map<String, Object> config, Integer organizationId, List<Integer> studentIds) {
    LocalDate from = parseDate(firstConfiguredValue(config, "fromDate", "startDate"));
    LocalDate to = parseDate(firstConfiguredValue(config, "toDate", "endDate"));
    if (from == null || to == null || studentIds.isEmpty()) return Map.of();
    Map<Integer, List<Attendance>> byStudent = attendanceRepository
        .findAllByOrganization_IdAndStudent_IdInAndAttendanceDateBetween(
            organizationId, studentIds, from, to)
        .stream().collect(Collectors.groupingBy(row -> row.getStudent().getId()));
    return byStudent.entrySet().stream().collect(Collectors.toMap(
        Map.Entry::getKey,
        entry -> entry.getValue().stream().filter(Attendance::isPresent).count()
            + "/" + entry.getValue().size()));
  }

  private record BatchContext(
      Map<Integer, Map<String, Object>> students,
      Map<String, Object> school,
      Map<String, Object> signatures,
      Map<Integer, String> attendance) {}

  private Map<String, Object> school(Integer organizationId) {
    Organization organization = organizationRepository.findById(organizationId).orElseThrow();
    Map<String, Object> school = new LinkedHashMap<>();
    school.put("id", organization.getId());
    school.put("name", organization.getName());
    school.put("logo", organization.getLogoUrl());
    school.put("logoHtml", organization.getLogoUrl() == null ? ""
        : "<img src=\"" + organization.getLogoUrl() + "\" style=\"max-height: 70px;\" />");
    school.put("address", organization.getAddress());
    school.put("city", organization.getCity());
    school.put("state", organization.getState());
    school.put("country", organization.getCountry());
    school.put("postalCode", organization.getPostalCode());
    school.put("fullAddress", joinReportFields(organization.getAddress(), organization.getCity(),
        organization.getState(), organization.getPostalCode()));
    school.put("phone", organization.getPhone());
    school.put("email", organization.getEmail());
    school.put("website", organization.getWebsite());
    school.put("udiseCode", organization.getUdiseCode());
    school.put("affiliationNo", organization.getAffiliationNumber());
    school.put("gstNo", organization.getGstNumber());
    school.put("panNo", organization.getPanNumber());
    school.put("stamp", organization.getStampUrl());
    school.put("principalSignature", organization.getPrincipalSignatureUrl());
    school.put("description", organization.getDescription());
    school.put("extraData", organization.getExtraData());
    return school;
  }

  private Map<String, Object> signatures(Map<String, Object> config, Integer organizationId) {
    Map<String, Object> signatures = new LinkedHashMap<>();
    signatures.put("classTeacher", "N/A");
    signatures.put("principal", "N/A");
    Map<String, Object> people = new LinkedHashMap<>();
    people.put("classTeacher", firstConfiguredValue(config, "classTeacherId", "classTeacher"));
    people.put("principal", firstConfiguredValue(config, "principalId", "principal"));
    Map<Integer, String> roleById = new LinkedHashMap<>();
    people.forEach((role, raw) -> { Integer id = parseInteger(raw); if (id != null) roleById.put(id, role); });
    Object staff = config.get("staff");
    Map<Integer, String> staffRoleById = new LinkedHashMap<>();
    if (staff instanceof Map<?, ?> peopleByRole)
      peopleByRole.forEach((role, raw) -> { Integer id = parseInteger(raw); if (id != null) staffRoleById.put(id, role.toString()); });
    java.util.Set<Integer> ids = new java.util.LinkedHashSet<>(roleById.keySet());
    ids.addAll(staffRoleById.keySet());
    if (!ids.isEmpty()) for (var user : userRepository.findAllByOrganization_IdAndIdIn(organizationId, ids)) {
      String name = joinReportFields(user.getFirstName(), user.getLastName());
      String role = roleById.get(user.getId());
      if (role != null) { signatures.put(role, name); signatures.put(role + "Url", user.getDigitalSignature()); }
      role = staffRoleById.get(user.getId());
      if (role != null) { signatures.put(role, name); signatures.put(role + "Url", user.getDigitalSignature()); }
    }
    return signatures;
  }

  private Object firstConfiguredValue(Map<String, Object> map, String... keys) {
    for (String key : keys)
      if (map.get(key) != null)
        return map.get(key);
    return null;
  }

  private Integer parseInteger(Object value) {
    if (value instanceof Number number)
      return number.intValue();
    try {
      return value == null ? null : Integer.valueOf(value.toString());
    } catch (NumberFormatException ignored) {
      return null;
    }
  }

  private String joinReportFields(Object... parts) {
    return Arrays.stream(parts).filter(Objects::nonNull).map(Object::toString).map(String::trim)
        .filter(value -> !value.isBlank()).collect(java.util.stream.Collectors.joining(" "));
  }

  private LocalDate parseDate(Object raw) {
    try {
      return raw == null ? null : LocalDate.parse(raw.toString().substring(0, 10));
    } catch (RuntimeException ignored) {
      return null;
    }
  }
}
