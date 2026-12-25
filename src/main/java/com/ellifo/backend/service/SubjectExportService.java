package com.ellifo.backend.service;

import com.ellifo.backend.dto.SubjectListItemResponseDto;
import com.ellifo.backend.dto.TeacherStandardSubjectResponseDto;
import com.ellifo.backend.dto.StandardResponseDto;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

/** Creates an Excel workbook from the same organization and assignment scope as the Subjects page. */
@Service
@RequiredArgsConstructor
public class SubjectExportService {
  private final StandardService standardService;
  private final SubjectService subjectService;
  private final TeacherStandardSubjectService assignmentService;

  public byte[] export(
      Integer userId,
      Integer organizationId,
      String role,
      Integer classId,
      Integer teacherId,
      String search) throws IOException {
    List<StandardResponseDto> classes = standardService.listForUser(userId).data();
    List<SubjectListItemResponseDto> subjects = subjectService.listByOrganization(organizationId).data();
    List<TeacherStandardSubjectResponseDto> assignments = "ADMIN".equalsIgnoreCase(role)
        ? assignmentService.listForCurrentOrganization().data()
        : assignmentService.listForUser().data();

    Map<Integer, String> classNames = new HashMap<>();
    classes.forEach(schoolClass -> classNames.put(schoolClass.id(), classLabel(schoolClass)));

    Map<Integer, List<TeacherStandardSubjectResponseDto>> assignmentsBySubject = new HashMap<>();
    assignments.forEach(assignment -> {
      if (assignment.subjectId() != null) {
        assignmentsBySubject.computeIfAbsent(assignment.subjectId(), ignored -> new ArrayList<>())
            .add(assignment);
      } else if (assignment.classTeacher() && assignment.standardId() != null) {
        subjects.stream()
            .filter(subject -> assignment.standardId().equals(subject.standardId()))
            .forEach(subject -> assignmentsBySubject
                .computeIfAbsent(subject.id(), ignored -> new ArrayList<>()).add(assignment));
      }
    });

    String normalizedSearch = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
    List<SubjectListItemResponseDto> matchingSubjects = subjects.stream()
        .filter(subject -> classId == null || classId.equals(subject.standardId()))
        .filter(subject -> normalizedSearch.isEmpty()
            || containsIgnoreCase(valueOrEmpty(subject.name()) + " " + valueOrEmpty(subject.code()), normalizedSearch))
        .filter(subject -> teacherId == null || assignmentsBySubject
            .getOrDefault(subject.id(), List.of()).stream()
            .anyMatch(assignment -> teacherId.equals(assignment.userId())))
        .sorted(Comparator.comparing(SubjectListItemResponseDto::name,
            Comparator.nullsFirst(String.CASE_INSENSITIVE_ORDER)))
        .toList();

    try (XSSFWorkbook workbook = new XSSFWorkbook();
        ByteArrayOutputStream output = new ByteArrayOutputStream()) {
      var sheet = workbook.createSheet("Subjects");
      var headerStyle = workbook.createCellStyle();
      headerStyle.setFillForegroundColor(IndexedColors.TEAL.getIndex());
      headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
      var headerFont = workbook.createFont();
      headerFont.setBold(true);
      headerFont.setColor(IndexedColors.WHITE.getIndex());
      headerStyle.setFont(headerFont);

      String[] headers = {"Subject", "Code", "Class", "Teachers", "Elective", "Active"};
      var header = sheet.createRow(0);
      for (int column = 0; column < headers.length; column++) {
        var cell = header.createCell(column);
        cell.setCellValue(headers[column]);
        cell.setCellStyle(headerStyle);
      }

      int rowNumber = 1;
      for (SubjectListItemResponseDto subject : matchingSubjects) {
        Set<String> teacherNames = new LinkedHashSet<>();
        for (TeacherStandardSubjectResponseDto assignment : assignmentsBySubject
            .getOrDefault(subject.id(), List.of())) {
          if (assignment.teacherName() != null && !assignment.teacherName().isBlank()) {
            teacherNames.add(assignment.teacherName());
          }
        }

        var row = sheet.createRow(rowNumber++);
        row.createCell(0).setCellValue(valueOrEmpty(subject.name()));
        row.createCell(1).setCellValue(valueOrEmpty(subject.code()));
        String className = subject.standardId() == null
            ? "All classes"
            : classNames.getOrDefault(subject.standardId(), "");
        row.createCell(2).setCellValue(className);
        row.createCell(3).setCellValue(String.join(", ", teacherNames));
        row.createCell(4).setCellValue(subject.elective() ? "Yes" : "No");
        row.createCell(5).setCellValue(subject.active() ? "Yes" : "No");
      }

      sheet.createFreezePane(0, 1);
      for (int column = 0; column < headers.length; column++) {
        sheet.autoSizeColumn(column);
        sheet.setColumnWidth(column, Math.min(sheet.getColumnWidth(column) + 512, 50 * 256));
      }
      workbook.write(output);
      return output.toByteArray();
    }
  }

  private String classLabel(StandardResponseDto schoolClass) {
    String section = schoolClass.section();
    return schoolClass.className()
        + (section == null || section.isBlank() ? "" : " - " + section);
  }

  private boolean containsIgnoreCase(String value, String query) {
    return value != null && value.toLowerCase(Locale.ROOT).contains(query);
  }

  private String valueOrEmpty(String value) {
    return value == null ? "" : value;
  }
}
