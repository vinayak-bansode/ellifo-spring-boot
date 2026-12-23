package com.ellifo.backend.service;

import org.springframework.stereotype.Service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.repository.UserRepository;
import com.ellifo.backend.security.RequiresRole;
import java.io.*;
import java.time.Instant;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class TeacherImportExportService {
  private final CurrentUserService current;
  private final UserRepository users;
  private final OrganizationRepository organizations;
  private final PasswordEncoder passwords;
  private final RolePermissionDefaults roleDefaults;
  public ResponseEntity<byte[]> template() throws Exception {
    try (XSSFWorkbook w = new XSSFWorkbook();
        ByteArrayOutputStream b = new ByteArrayOutputStream()) {
      var s = w.createSheet("Teachers");
      String[] h = {"first_name", "last_name", "email", "phone", "role"};
      var row = s.createRow(0);
      for (int i = 0; i < h.length; i++) {
        row.createCell(i).setCellValue(h[i]);
        s.setColumnWidth(i, 22 * 256);
      }
      var p = s.createRow(1);
      String[] sample = {"Priya", "Sharma", "priya.sharma@school.com", "9876543210", "TEACHER"};
      for (int i = 0; i < sample.length; i++) p.createCell(i).setCellValue(sample[i]);
      var n = w.createSheet("Instructions");
      String[][] notes = {
        {"Field", "Required", "Notes"},
        {"first_name", "YES", "Teacher first name"},
        {"last_name", "YES", "Teacher last name"},
        {"email", "YES", "Must be unique"},
        {"phone", "NO", "10 digit phone number"},
        {"role", "NO", "TEACHER or ADMIN"}
      };
      for (int r = 0; r < notes.length; r++) {
        var nr = n.createRow(r);
        for (int c = 0; c < notes[r].length; c++) nr.createCell(c).setCellValue(notes[r][c]);
      }
      w.write(b);
      return download(b.toByteArray(), "teacher_import_template.xlsx");
    }
  }
  public ResponseEntity<byte[]> export() throws Exception {
    try (XSSFWorkbook w = new XSSFWorkbook();
        ByteArrayOutputStream b = new ByteArrayOutputStream()) {
      var s = w.createSheet("Teachers");
      String[] h = {"first_name", "last_name", "email", "phone", "role", "is_active", "joined_at"};
      var head = s.createRow(0);
      for (int i = 0; i < h.length; i++) head.createCell(i).setCellValue(h[i]);
      int i = 1;
      for (User u :
          users.findAllByOrganization_Id(current.organizationId()).stream()
              .filter(x -> List.of("TEACHER", "ADMIN").contains(x.getRole()))
              .sorted(Comparator.comparing(User::getRole).thenComparing(User::getFirstName))
              .toList()) {
        var r = s.createRow(i++);
        r.createCell(0).setCellValue(u.getFirstName());
        r.createCell(1).setCellValue(u.getLastName());
        r.createCell(2).setCellValue(u.getEmail());
        r.createCell(3).setCellValue(Objects.toString(u.getPhone(), ""));
        r.createCell(4).setCellValue(u.getRole());
        r.createCell(5).setCellValue(u.isActive() ? "TRUE" : "FALSE");
        r.createCell(6).setCellValue(u.getCreatedAt() == null ? "" : u.getCreatedAt().toString());
      }
      w.write(b);
      return download(b.toByteArray(), "teachers_export_" + java.time.LocalDate.now() + ".xlsx");
    }
  }
  public ApiResponseDto<?> importFile(MultipartFile file) throws Exception {
    if (file.isEmpty())
      throw new org.springframework.web.server.ResponseStatusException(
          HttpStatus.BAD_REQUEST, "No file uploaded");
    Integer organizationId = current.organizationId();
    var organization = organizations.findById(organizationId).orElseThrow();
    Map<String, User> knownTeachers = existingTeachersByEmail(organizationId);
    TeacherImportResults result = new TeacherImportResults();
    List<User> pendingUsers = new ArrayList<>();
    try (Workbook w = WorkbookFactory.create(file.getInputStream())) {
      Sheet s = w.getSheetAt(0);
      DataFormatter fmt = new DataFormatter();
      Map<String, Integer> columns = teacherColumns(s.getRow(0), fmt);
      readTeacherRows(s, columns, fmt, organization, knownTeachers, pendingUsers, result);
    }
    users.saveAll(pendingUsers);
    result.createdTeachers().addAll(pendingUsers.stream().map(this::createdTeacher).toList());
    return teacherImportResponse(result);
  }

  /** Loads the organization's existing emails once so spreadsheet rows need no database lookup. */
  private Map<String, User> existingTeachersByEmail(Integer organizationId) {
    Map<String, User> existingByEmail = new HashMap<>();
    for (User user : users.findAllByOrganization_Id(organizationId)) {
      existingByEmail.put(user.getEmail().toLowerCase(Locale.ROOT), user);
    }
    return existingByEmail;
  }

  private Map<String, Integer> teacherColumns(Row header, DataFormatter formatter) {
    Map<String, Integer> columns = new HashMap<>();
    for (Cell cell : header) {
      columns.put(
          formatter.formatCellValue(cell).trim().toLowerCase(Locale.ROOT), cell.getColumnIndex());
    }
    return columns;
  }

  /** Collects row errors and valid users while tracking duplicates within the uploaded file. */
  private void readTeacherRows(
      Sheet sheet,
      Map<String, Integer> columns,
      DataFormatter formatter,
      com.ellifo.backend.entity.Organization organization,
      Map<String, User> knownTeachers,
      List<User> pendingUsers,
      TeacherImportResults result) {
    for (int index = 1; index <= sheet.getLastRowNum(); index++) {
      Row row = sheet.getRow(index);
      if (row == null) continue;
      result.incrementTotalRows();
      TeacherImportRow teacher = teacherImportRow(row, index + 1, columns, formatter);
      if (!validateRequiredFields(teacher, result) || !validateEmail(teacher, result)) continue;
      teacher = withValidRole(teacher);
      User existing = knownTeachers.get(teacher.email());
      if (existing != null) {
        result.addDuplicate(teacher, existing);
        continue;
      }
      User user = newTeacher(teacher, organization);
      pendingUsers.add(user);
      knownTeachers.put(teacher.email(), user);
    }
  }

  private TeacherImportRow teacherImportRow(
      Row row, int rowNumber, Map<String, Integer> columns, DataFormatter formatter) {
    return new TeacherImportRow(
        rowNumber,
        cell(row, columns, "first_name", formatter),
        cell(row, columns, "last_name", formatter),
        cell(row, columns, "email", formatter).toLowerCase(Locale.ROOT),
        cell(row, columns, "phone", formatter),
        cell(row, columns, "role", formatter));
  }

  private boolean validateRequiredFields(TeacherImportRow row, TeacherImportResults result) {
    if (!row.firstName().isBlank() && !row.lastName().isBlank() && !row.email().isBlank())
      return true;
    result.addError(row, "Missing required fields: first_name, last_name and email");
    return false;
  }

  private boolean validateEmail(TeacherImportRow row, TeacherImportResults result) {
    if (row.email().matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) return true;
    result.addError(row, "Invalid email format: " + row.email());
    return false;
  }

  private TeacherImportRow withValidRole(TeacherImportRow row) {
    String role = row.role().isBlank() ? "TEACHER" : row.role().toUpperCase(Locale.ROOT);
    if (!List.of("TEACHER", "ADMIN").contains(role)) role = "TEACHER";
    return row.withRole(role);
  }

  private User newTeacher(
      TeacherImportRow row, com.ellifo.backend.entity.Organization organization) {
    User user = new User();
    user.setOrganization(organization);
    user.setFirstName(row.firstName());
    user.setLastName(row.lastName());
    user.setEmail(row.email());
    user.setPhone(row.phone().isBlank() ? null : row.phone());
    user.setRole(row.role());
    user.setUserType("SCHOOL");
    user.setPermissions(new ArrayList<>(roleDefaults.forRole(user.getRole())));
    user.setPassword(passwords.encode(UUID.randomUUID().toString()));
    user.setVerified(false);
    user.setActive(true);
    user.setMustChangePassword(true);
    user.setCreatedAt(Instant.now());
    user.setUpdatedAt(Instant.now());
    return user;
  }

  private Map<String, Object> createdTeacher(User user) {
    return Map.of(
        "id", user.getId(),
        "name", user.getFirstName() + " " + user.getLastName(),
        "email", user.getEmail(),
        "role", user.getRole());
  }

  private ApiResponseDto<?> teacherImportResponse(TeacherImportResults result) {
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("total_rows", result.totalRows());
    data.put("created_count", result.createdTeachers().size());
    data.put("error_count", result.errors().size());
    data.put("duplicate_count", result.duplicates().size());
    data.put("created_teachers", result.createdTeachers());
    if (!result.errors().isEmpty()) data.put("errors", result.errors());
    if (!result.duplicates().isEmpty()) data.put("skipped_duplicates", result.duplicates());
    return ApiResponseDto.success("Teacher import completed", data);
  }

  private record TeacherImportRow(
      int rowNumber, String firstName, String lastName, String email, String phone, String role) {
    TeacherImportRow withRole(String value) {
      return new TeacherImportRow(rowNumber, firstName, lastName, email, phone, value);
    }
  }

  private static final class TeacherImportResults {
    private int totalRows;
    private final List<Map<String, Object>> errors = new ArrayList<>();
    private final List<Map<String, Object>> duplicates = new ArrayList<>();
    private final List<Map<String, Object>> createdTeachers = new ArrayList<>();

    void incrementTotalRows() { totalRows++; }
    int totalRows() { return totalRows; }
    List<Map<String, Object>> errors() { return errors; }
    List<Map<String, Object>> duplicates() { return duplicates; }
    List<Map<String, Object>> createdTeachers() { return createdTeachers; }

    void addError(TeacherImportRow row, String message) {
      errors.add(Map.of("row", row.rowNumber(), "name", row.firstName() + " " + row.lastName(), "error", message));
    }

    void addDuplicate(TeacherImportRow row, User existing) {
      duplicates.add(
          Map.of(
              "row", row.rowNumber(),
              "name", row.firstName() + " " + row.lastName(),
              "email", row.email(),
              "existing_name", existing.getFirstName() + " " + existing.getLastName(),
              "message", "Email already exists"));
    }
  }

  private String cell(Row r, Map<String, Integer> c, String k, DataFormatter f) {
    Integer i = c.get(k);
    return i == null || r.getCell(i) == null ? "" : f.formatCellValue(r.getCell(i)).trim();
  }

  private ResponseEntity<byte[]> download(byte[] b, String name) {
    return ResponseEntity.ok()
        .contentType(
            MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename(name).build().toString())
        .body(b);
  }
}
