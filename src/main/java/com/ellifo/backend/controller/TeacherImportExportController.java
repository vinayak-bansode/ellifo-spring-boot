package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.repository.UserRepository;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.CurrentUserService;
import com.ellifo.backend.service.RolePermissionDefaults;
import java.io.*;
import java.time.Instant;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/teacher-import-export")
@RequiredArgsConstructor
public class TeacherImportExportController {
  private final CurrentUserService current;
  private final UserRepository users;
  private final OrganizationRepository organizations;
  private final PasswordEncoder passwords;
  private final RolePermissionDefaults roleDefaults;

  @GetMapping("/template")
  @RequiresRole({"ADMIN"})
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

  @GetMapping("/export")
  @RequiresRole({"ADMIN"})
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

  @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @RequiresRole({"ADMIN"})
  public ApiResponseDto<?> importFile(@RequestParam("file") MultipartFile file) throws Exception {
    if (file.isEmpty())
      throw new org.springframework.web.server.ResponseStatusException(
          HttpStatus.BAD_REQUEST, "No file uploaded");
    int created = 0, total = 0;
    List<Map<String, Object>> errors = new ArrayList<>(),
        duplicates = new ArrayList<>(),
        createdTeachers = new ArrayList<>();
    try (Workbook w = WorkbookFactory.create(file.getInputStream())) {
      Sheet s = w.getSheetAt(0);
      DataFormatter fmt = new DataFormatter();
      Row header = s.getRow(0);
      Map<String, Integer> columns = new HashMap<>();
      for (Cell c : header)
        columns.put(fmt.formatCellValue(c).trim().toLowerCase(), c.getColumnIndex());
      for (int i = 1; i <= s.getLastRowNum(); i++) {
        Row row = s.getRow(i);
        if (row == null) continue;
        total++;
        String first = cell(row, columns, "first_name", fmt),
            last = cell(row, columns, "last_name", fmt),
            email = cell(row, columns, "email", fmt).toLowerCase(Locale.ROOT),
            phone = cell(row, columns, "phone", fmt),
            role = cell(row, columns, "role", fmt);
        if (role.isBlank()) role = "TEACHER";
        if (first.isBlank() || last.isBlank() || email.isBlank()) {
          errors.add(
              Map.of(
                  "row",
                  i + 1,
                  "name",
                  first + " " + last,
                  "error",
                  "Missing required fields: first_name, last_name and email"));
          continue;
        }
        if (!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
          errors.add(
              Map.of(
                  "row",
                  i + 1,
                  "name",
                  first + " " + last,
                  "error",
                  "Invalid email format: " + email));
          continue;
        }
        if (!List.of("TEACHER", "ADMIN").contains(role.toUpperCase(Locale.ROOT))) role = "TEACHER";
        var existing =
            users.findAllByOrganization_Id(current.organizationId()).stream()
                .filter(u -> u.getEmail().equalsIgnoreCase(email))
                .findFirst();
        if (existing.isPresent()) {
          duplicates.add(
              Map.of(
                  "row",
                  i + 1,
                  "name",
                  first + " " + last,
                  "email",
                  email,
                  "existing_name",
                  existing.get().getFirstName() + " " + existing.get().getLastName(),
                  "message",
                  "Email already exists"));
          continue;
        }
        User u = new User();
        u.setOrganization(organizations.findById(current.organizationId()).orElseThrow());
        u.setFirstName(first);
        u.setLastName(last);
        u.setEmail(email);
        u.setPhone(phone.isBlank() ? null : phone);
        u.setRole(role.toUpperCase(Locale.ROOT));
        u.setUserType("SCHOOL");
        u.setPermissions(new ArrayList<>(roleDefaults.forRole(u.getRole())));
        u.setPassword(passwords.encode(UUID.randomUUID().toString()));
        u.setVerified(false);
        u.setActive(true);
        u.setMustChangePassword(true);
        u.setCreatedAt(Instant.now());
        u.setUpdatedAt(Instant.now());
        users.save(u);
        created++;
        createdTeachers.add(
            Map.of(
                "id", u.getId(), "name", first + " " + last, "email", email, "role", u.getRole()));
      }
    }
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("total_rows", total);
    data.put("created_count", created);
    data.put("error_count", errors.size());
    data.put("duplicate_count", duplicates.size());
    data.put("created_teachers", createdTeachers);
    if (!errors.isEmpty()) data.put("errors", errors);
    if (!duplicates.isEmpty()) data.put("skipped_duplicates", duplicates);
    return ApiResponseDto.success("Teacher import completed", data);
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
