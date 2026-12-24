package com.ellifo.backend.service;

import org.springframework.stereotype.Service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.ReportDownloadQueryDto;
import com.ellifo.backend.entity.*;
import com.ellifo.backend.repository.*;
import com.ellifo.backend.security.RequiresRole;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ReportsService {
    private final CurrentUserService current;
    private final StudentStandardRepository enrollments;
    private final StudentFeeRepository fees;
    private final AttendanceRepository attendance;
    private static final List<Map<String, Object>> REPORTS = List.of(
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

    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> download(
            String reportKey, ReportDownloadQueryDto q) throws Exception {
        Map<String, Object> meta = reportMetadata(reportKey);
        validateReportFilters(meta, q);
        Integer org = current.organizationId(),
                year = q.getAcademicYearId(),
                standard = q.getStandardId();
        try (XSSFWorkbook wb = new XSSFWorkbook();
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            var sheet = wb.createSheet(
                    String.valueOf(meta.get("name"))
                            .substring(0, Math.min(31, String.valueOf(meta.get("name")).length())));
            var head = sheet.createRow(0);
            List<String> cols = List.of(
                    "ID", "Student", "Class", "Section", "Date", "Present", "Fee", "Paid", "Balance",
                    "Status");
            writeReportHeader(head, cols);
            writeReportRows(sheet, reportKey, org, year, standard, q);
            sizeReportColumns(sheet, cols.size());
            wb.write(out);
            return reportDownloadResponse(reportKey, out.toByteArray());
        }
    }

    private Map<String, Object> reportMetadata(String reportKey) {
        return REPORTS.stream()
                .filter(report -> reportKey.equals(report.get("key")))
                .findFirst()
                .orElseThrow(
                        () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Report not found"));
    }

    private void validateReportFilters(Map<String, Object> metadata, ReportDownloadQueryDto query) {
        for (Object rawFilter : (List<?>) metadata.get("filters")) {
            if (!(rawFilter instanceof Map<?, ?> filter)
                    || !Boolean.TRUE.equals(filter.get("required"))) continue;
            String key = String.valueOf(filter.get("key"));
            if (!query.hasValue(key))
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Missing required filter: " + key);
        }
    }

    private void writeReportHeader(org.apache.poi.ss.usermodel.Row header, List<String> columns) {
        for (int index = 0; index < columns.size(); index++)
            header.createCell(index).setCellValue(columns.get(index));
    }

    private void writeReportRows(
            org.apache.poi.ss.usermodel.Sheet sheet,
            String reportKey,
            Integer organizationId,
            Integer yearId,
            Integer standardId,
            ReportDownloadQueryDto query) {
        if (reportKey.startsWith("fee_") && !reportKey.equals("fee_structure_report")) {
            writeFeeReportRows(sheet, organizationId, yearId, standardId);
            return;
        }
        if (reportKey.startsWith("attendance_")) {
            writeAttendanceReportRows(sheet, organizationId, yearId, query);
            return;
        }
        writeStudentReportRows(sheet, organizationId, yearId, standardId);
    }

    /** Preloads enrollments once so fee rows can be filtered without per-fee queries. */
    private void writeFeeReportRows(
            org.apache.poi.ss.usermodel.Sheet sheet,
            Integer organizationId,
            Integer yearId,
            Integer standardId) {
        Map<Integer, Integer> standardByStudent = enrollments
                .findAllByOrganization_IdAndAcademicYear_Id(organizationId, yearId)
                .stream()
                .collect(java.util.stream.Collectors.toMap(
                        enrollment -> enrollment.getStudent().getId(),
                        enrollment -> enrollment.getStandard().getId(),
                        (first, ignored) -> first));
        int rowIndex = 1;
        for (StudentFee fee : fees.findAllByOrganization_IdAndAcademicYear_Id(organizationId, yearId)) {
            if (standardId != null
                    && !standardId.equals(standardByStudent.get(fee.getStudent().getId())))
                continue;
            org.apache.poi.ss.usermodel.Row row = sheet.createRow(rowIndex++);
            row.createCell(0).setCellValue(fee.getStudent().getId());
            row.createCell(1)
                    .setCellValue(fee.getStudent().getFirstName() + " " + fee.getStudent().getLastName());
            row.createCell(2).setCellValue(fee.getStudent().getClassName());
            row.createCell(3).setCellValue(fee.getStudent().getSection());
            row.createCell(6).setCellValue(fee.getTotalAmount().doubleValue());
            row.createCell(7).setCellValue(fee.getPaidAmount().doubleValue());
            row.createCell(8).setCellValue(fee.getBalanceAmount().doubleValue());
            row.createCell(9).setCellValue(fee.getStatus().name());
        }
    }

    private void writeAttendanceReportRows(
            org.apache.poi.ss.usermodel.Sheet sheet,
            Integer organizationId,
            Integer yearId,
            ReportDownloadQueryDto query) {
        LocalDate from = query.getDateFrom() != null
                ? LocalDate.parse(query.getDateFrom())
                : LocalDate.of(query.getYear() == null ? 2026 : query.getYear(), 1, 1);
        LocalDate to = query.getDateTo() != null ? LocalDate.parse(query.getDateTo()) : LocalDate.now();
        int rowIndex = 1;
        for (Attendance record : attendance
                .findAllByOrganization_IdAndAcademicYear_IdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
                        organizationId, yearId, from, to)) {
            org.apache.poi.ss.usermodel.Row row = sheet.createRow(rowIndex++);
            row.createCell(0).setCellValue(record.getStudent().getId());
            row.createCell(1)
                    .setCellValue(record.getStudent().getFirstName() + " " + record.getStudent().getLastName());
            row.createCell(4).setCellValue(String.valueOf(record.getAttendanceDate()));
            row.createCell(5).setCellValue(record.isPresent() ? "Present" : "Absent");
        }
    }

    private void writeStudentReportRows(
            org.apache.poi.ss.usermodel.Sheet sheet,
            Integer organizationId,
            Integer yearId,
            Integer standardId) {
        int rowIndex = 1;
        for (StudentStandard enrollment :
                enrollments.findAllByOrganization_IdAndAcademicYear_Id(organizationId, yearId)) {
            if (standardId != null && !enrollment.getStandard().getId().equals(standardId)) continue;
            Student student = enrollment.getStudent();
            org.apache.poi.ss.usermodel.Row row = sheet.createRow(rowIndex++);
            row.createCell(0).setCellValue(student.getId());
            row.createCell(1).setCellValue(student.getFirstName() + " " + student.getLastName());
            row.createCell(2).setCellValue(enrollment.getStandard().getClassName());
            row.createCell(3).setCellValue(Objects.toString(enrollment.getStandard().getSection(), ""));
        }
    }

    private void sizeReportColumns(org.apache.poi.ss.usermodel.Sheet sheet, int columnCount) {
        for (int index = 0; index < columnCount; index++) sheet.autoSizeColumn(index);
    }

    private ResponseEntity<byte[]> reportDownloadResponse(String reportKey, byte[] workbookBytes) {
        return ResponseEntity.ok()
                .contentType(
                        MediaType.parseMediaType(
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + reportKey + "_" + System.currentTimeMillis() + ".xlsx\"")
                .body(workbookBytes);
    }

    private static Integer parseNumber(String x) {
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
            if (f.isBlank())
                continue;
            String type = f.equals("academic_year_id")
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
