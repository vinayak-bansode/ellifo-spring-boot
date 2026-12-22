package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.*;
import com.ellifo.backend.repository.*;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.CurrentUserService;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/reports")
@RequiredArgsConstructor
public class ReportsController {
  private final CurrentUserService current;
  private final StudentStandardRepository enrollments;
  private final StudentFeeRepository fees;
  private final AttendanceRepository attendance;
  private static final List<Map<String, Object>> REPORTS =
      List.of(
          meta(
              "student_master_list",
              "Student Master List",
              "Student",
              "academic_year_id,standard_id"),
          meta(
              "student_strength_summary",
              "Student Strength Summary",
              "Student",
              "academic_year_id"),
          meta(
              "student_category_wise",
              "Category-wise Student Report",
              "Student",
              "academic_year_id,standard_id"),
          meta("student_dropout_report", "Student Dropout Report", "Student", "academic_year_id"),
          meta(
              "student_midday_meal",
              "Mid-Day Meal Eligible Students",
              "Student",
              "academic_year_id,standard_id"),
          meta(
              "attendance_monthly_summary",
              "Monthly Attendance Summary",
              "Attendance",
              "academic_year_id,month,year"),
          meta(
              "attendance_class_wise_daily",
              "Daily Attendance Register",
              "Attendance",
              "academic_year_id,standard_id,date_from,date_to"),
          meta(
              "attendance_low_percentage",
              "Low Attendance Report",
              "Attendance",
              "academic_year_id,date_from,date_to"),
          meta("fee_collection_report", "Fee Collection Report", "Fee", "academic_year_id"),
          meta("fee_defaulters_report", "Fee Defaulters Report", "Fee", "academic_year_id"),
          meta("fee_class_wise_summary", "Class-wise Fee Summary", "Fee", "academic_year_id"),
          meta("fee_structure_report", "Fee Structure Report", "Fee", ""),
          meta("teacher_master_list", "Teacher Master List", "Teacher", ""),
          meta("teacher_subject_mapping", "Teacher Subject Mapping", "Teacher", "academic_year_id"),
          meta("udise_enrollment", "U-DISE Enrollment Report", "Government", "academic_year_id"));

  @GetMapping("/list")
  @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
  public ApiResponseDto<?> list() {
    Map<String, List<Map<String, Object>>> grouped = new LinkedHashMap<>();
    REPORTS.forEach(
        r -> grouped.computeIfAbsent((String) r.get("category"), x -> new ArrayList<>()).add(r));
    return ApiResponseDto.success(
        Map.of(
            "reports",
            REPORTS,
            "grouped",
            grouped,
            "total",
            REPORTS.size(),
            "categories",
            new ArrayList<>(grouped.keySet())));
  }

  @GetMapping("/download/{reportKey}")
  @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
  @Transactional(readOnly = true)
  public ResponseEntity<byte[]> download(
      @PathVariable String reportKey, @RequestParam Map<String, String> q) throws Exception {
    Map<String, Object> meta =
        REPORTS.stream()
            .filter(x -> reportKey.equals(x.get("key")))
            .findFirst()
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Report not found"));
    for (String key : ((String) meta.get("required")).split(","))
      if (!key.isBlank() && (q.get(key) == null || q.get(key).isBlank()))
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Missing required filter: " + key);
    Integer org = current.organizationId(),
        year = num(q.get("academic_year_id")),
        standard = num(q.get("standard_id"));
    try (XSSFWorkbook wb = new XSSFWorkbook();
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      var sheet =
          wb.createSheet(
              String.valueOf(meta.get("name"))
                  .substring(0, Math.min(31, String.valueOf(meta.get("name")).length())));
      var head = sheet.createRow(0);
      List<String> cols =
          List.of(
              "ID", "Student", "Class", "Section", "Date", "Present", "Fee", "Paid", "Balance",
              "Status");
      for (int i = 0; i < cols.size(); i++) head.createCell(i).setCellValue(cols.get(i));
      int r = 1;
      if (reportKey.startsWith("fee_") && !reportKey.equals("fee_structure_report")) {
        for (StudentFee f : fees.findAllByOrganization_IdAndAcademicYear_Id(org, year)) {
          if (standard != null
              && enrollments
                  .findByStudent_IdAndOrganization_IdAndAcademicYear_Id(
                      f.getStudent().getId(), org, year)
                  .map(x -> !x.getStandard().getId().equals(standard))
                  .orElse(true)) continue;
          var row = sheet.createRow(r++);
          row.createCell(0).setCellValue(f.getStudent().getId());
          row.createCell(1)
              .setCellValue(f.getStudent().getFirstName() + " " + f.getStudent().getLastName());
          row.createCell(2).setCellValue(f.getStudent().getClassName());
          row.createCell(3).setCellValue(f.getStudent().getSection());
          row.createCell(6).setCellValue(f.getTotalAmount().doubleValue());
          row.createCell(7).setCellValue(f.getPaidAmount().doubleValue());
          row.createCell(8).setCellValue(f.getBalanceAmount().doubleValue());
          row.createCell(9).setCellValue(f.getStatus().name());
        }
      } else if (reportKey.startsWith("attendance_")) {
        for (Attendance a :
            attendance
                .findAllByOrganization_IdAndAcademicYear_IdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
                    org,
                    year,
                    q.containsKey("date_from")
                        ? LocalDate.parse(q.get("date_from"))
                        : LocalDate.of(Integer.parseInt(q.getOrDefault("year", "2026")), 1, 1),
                    q.containsKey("date_to")
                        ? LocalDate.parse(q.get("date_to"))
                        : LocalDate.now())) {
          var row = sheet.createRow(r++);
          row.createCell(0).setCellValue(a.getStudent().getId());
          row.createCell(1)
              .setCellValue(a.getStudent().getFirstName() + " " + a.getStudent().getLastName());
          row.createCell(4).setCellValue(String.valueOf(a.getAttendanceDate()));
          row.createCell(5).setCellValue(a.isPresent() ? "Present" : "Absent");
        }
      } else {
        for (StudentStandard e :
            enrollments.findAllByOrganization_IdAndAcademicYear_Id(org, year)) {
          if (standard != null && !e.getStandard().getId().equals(standard)) continue;
          var s = e.getStudent();
          var row = sheet.createRow(r++);
          row.createCell(0).setCellValue(s.getId());
          row.createCell(1).setCellValue(s.getFirstName() + " " + s.getLastName());
          row.createCell(2).setCellValue(e.getStandard().getClassName());
          row.createCell(3).setCellValue(Objects.toString(e.getStandard().getSection(), ""));
        }
      }
      for (int i = 0; i < cols.size(); i++) sheet.autoSizeColumn(i);
      wb.write(out);
      return ResponseEntity.ok()
          .contentType(
              MediaType.parseMediaType(
                  "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
          .header(
              HttpHeaders.CONTENT_DISPOSITION,
              "attachment; filename=\"" + reportKey + "_" + System.currentTimeMillis() + ".xlsx\"")
          .body(out.toByteArray());
    }
  }

  private static Integer num(String x) {
    try {
      return x == null ? null : Integer.valueOf(x);
    } catch (Exception e) {
      return null;
    }
  }

  private static Map<String, Object> meta(
      String key, String name, String category, String required) {
    List<Map<String, Object>> fs = new ArrayList<>();
    for (String f : required.split(",")) {
      if (f.isBlank()) continue;
      String type =
          f.equals("academic_year_id")
              ? "academic_year"
              : f.equals("standard_id") ? "standard" : f.contains("date") ? "date" : "number";
      fs.add(Map.of("key", f, "label", f, "type", type, "required", !f.equals("standard_id")));
    }
    return Map.of(
        "key",
        key,
        "name",
        name,
        "description",
        name,
        "category",
        category,
        "filters",
        fs,
        "required",
        required);
  }
}
