package com.ellifo.backend.service;

import com.ellifo.backend.entity.Standard;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.Student;
import com.ellifo.backend.entity.StudentStandard;
import com.ellifo.backend.dto.StudentStandardListItemDto;
import com.ellifo.backend.repository.StandardRepository;
import com.ellifo.backend.repository.StudentRepository;
import com.ellifo.backend.repository.StudentStandardRepository;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.io.InputStreamReader;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class StudentImportExportService {
  private static final List<String> COLUMNS =
      List.of(
          "first_name",
          "middle_name",
          "last_name",
          "email",
          "phone",
          "alternate_phone",
          "date_of_birth",
          "gender",
          "blood_group",
          "aadhar_number",
          "address",
          "city",
          "state",
          "postal_code",
          "country",
          "parent_name",
          "parent_phone",
          "parent_email",
          "parent_occupation",
          "roll_number",
          "registration_number",
          "admission_date",
          "admission_number",
          "enrollment_id",
          "remarks",
          "status");

  private final StandardRepository standardRepository;
  private final StudentRepository studentRepository;
  private final StudentStandardRepository studentStandardRepository;
  private final CurrentUserService currentUserService;

  public byte[] templateForCurrentOrganization(Integer standardId) {
    return template(currentUserService.organizationId(), standardId);
  }

  public byte[] templateForCurrentOrganization() {
    return sampleWorkbookBytes(
        "Students",
        COLUMNS,
        List.of(
            "Rahul",
            "",
            "Sharma",
            "rahul.sharma@example.com",
            "9876543210",
            "",
            "2005-05-15",
            "MALE",
            "B+",
            "",
            "",
            "",
            "",
            "",
            "India",
            "",
            "",
            "",
            "",
            "",
            "",
            LocalDate.now().toString(),
            "",
            "",
            "",
            "ACTIVE"));
  }

  public byte[] exportForCurrentOrganization(Integer standardId, String format) {
    byte[] full = exportForCurrentOrganization(standardId);
    if ("all".equals(format)) return full;
    Set<String> columns = switch (format) {
      case "basic" -> Set.of("first_name", "middle_name", "last_name", "date_of_birth", "gender", "phone", "email", "class_name", "section");
      case "parents" -> Set.of("first_name", "last_name", "roll_number", "parent_name", "parent_phone", "parent_email", "parent_occupation", "class_name", "section");
      case "academic" -> Set.of("first_name", "last_name", "roll_number", "registration_number", "admission_date", "admission_number", "enrollment_id", "status", "class_name", "section", "stream");
      default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown student export format");
    };
    try (var workbook = WorkbookFactory.create(new ByteArrayInputStream(full))) {
      var sheet = workbook.getSheetAt(0);
      List<Integer> indexes = new ArrayList<>();
      List<String> headers = new ArrayList<>();
      DataFormatter formatter = new DataFormatter(Locale.ROOT);
      for (Cell cell : sheet.getRow(0)) if (columns.contains(formatter.formatCellValue(cell))) { indexes.add(cell.getColumnIndex()); headers.add(formatter.formatCellValue(cell)); }
      List<List<String>> rows = new ArrayList<>();
      for (int i = 1; i <= sheet.getLastRowNum(); i++) {
        Row row = sheet.getRow(i); if (row == null) continue;
        rows.add(indexes.stream().map(index -> formatter.formatCellValue(row.getCell(index))).toList());
      }
      try (var output = new XSSFWorkbook(); var bytes = new ByteArrayOutputStream()) {
        var target = output.createSheet("Students");
        Row header = target.createRow(0);
        for (int c = 0; c < headers.size(); c++) header.createCell(c).setCellValue(headers.get(c));
        for (int r = 0; r < rows.size(); r++) {
          Row targetRow = target.createRow(r + 1);
          for (int c = 0; c < headers.size(); c++) targetRow.createCell(c).setCellValue(rows.get(r).get(c));
        }
        for (int c = 0; c < headers.size(); c++) target.autoSizeColumn(c);
        output.write(bytes); return bytes.toByteArray();
      }
    } catch (IOException ex) { throw new IllegalStateException("Could not prepare student export", ex); }
  }

  public byte[] exportForCurrentOrganization(Integer standardId) {
    if (standardId != 0) return export(currentUserService.organizationId(), standardId);
    List<String> headers = new ArrayList<>(COLUMNS);
    headers.addAll(List.of("class_name", "section", "stream"));
    List<List<String>> rows = studentStandardRepository.findAllByOrganization_IdAndAcademicYear_Id(
        currentUserService.organizationId(), currentUserService.academicYearId()).stream().map(mapping -> {
          List<String> row = new ArrayList<>(studentRow(mapping.getStudent()));
          Standard standard = mapping.getStandard();
          row.add(standard.getClassName());
          row.add(standard.getSection() == null ? "" : standard.getSection());
          row.add(standard.getStream() == null ? "" : standard.getStream());
          return row;
        }).toList();
    return workbookBytes("Students", headers, rows);
  }

  public Map<String, Object> importForCurrentOrganization(Integer standardId, MultipartFile file) {
    return importStudents(currentUserService.organizationId(), standardId, file);
  }

  public Map<String, Object> previewForCurrentOrganization(MultipartFile file) {
    if (file == null || file.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A spreadsheet file is required");
    }
    try {
      List<String> headers;
      List<List<String>> rows = new ArrayList<>();
      int totalRows = 0;
      String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
      if (filename.endsWith(".csv")) {
        try (var reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
          String headerLine = reader.readLine();
          if (headerLine == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The spreadsheet is empty");
          headers = parseCsvRow(headerLine);
          String line;
          while ((line = reader.readLine()) != null) {
            List<String> values = parseCsvRow(line);
            if (values.stream().allMatch(String::isBlank)) continue;
            totalRows++;
            if (rows.size() < 100) {
              while (values.size() < headers.size()) values.add("");
              rows.add(values.subList(0, Math.min(headers.size(), values.size())));
            }
          }
        }
      } else {
        try (var workbook = WorkbookFactory.create(file.getInputStream())) {
          var sheet = workbook.getNumberOfSheets() == 0 ? null : workbook.getSheetAt(0);
          if (sheet == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The spreadsheet is empty");
          DataFormatter formatter = new DataFormatter(Locale.ROOT);
          Row headerRow = sheet.getRow(sheet.getFirstRowNum());
          if (headerRow == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The spreadsheet has no header row");
          headers = new ArrayList<>();
          for (int column = 0; column < headerRow.getLastCellNum(); column++) {
            Cell cell = headerRow.getCell(column);
            headers.add(cell == null ? "" : formatter.formatCellValue(cell).trim());
          }
          for (int rowNumber = headerRow.getRowNum() + 1; rowNumber <= sheet.getLastRowNum(); rowNumber++) {
            Row row = sheet.getRow(rowNumber);
            if (row == null || isBlank(row, formatter)) continue;
            totalRows++;
            if (rows.size() < 100) {
              List<String> values = new ArrayList<>();
              for (int column = 0; column < headers.size(); column++) {
                Cell cell = row.getCell(column);
                values.add(cell == null ? "" : formatter.formatCellValue(cell));
              }
              rows.add(values);
            }
          }
        }
      }
      Map<String, Object> preview = new LinkedHashMap<>();
      preview.put("sheet", "Students");
      preview.put("headers", headers);
      preview.put("rows", rows);
      preview.put("total_rows", totalRows);
      preview.put("truncated", totalRows > rows.size());
      preview.put("fields", COLUMNS);
      preview.put("class_fields", List.of("class_name", "section", "stream"));
      preview.put("required_fields", List.of("first_name", "last_name", "phone"));
      return preview;
    } catch (IOException exception) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read the spreadsheet");
    }
  }

  /** Parses one RFC 4180 style CSV row, including escaped quotes and commas in quoted cells. */
  private List<String> parseCsvRow(String line) {
    List<String> values = new ArrayList<>();
    StringBuilder value = new StringBuilder();
    boolean quoted = false;
    for (int index = 0; index < line.length(); index++) {
      char character = line.charAt(index);
      if (character == '"') {
        if (quoted && index + 1 < line.length() && line.charAt(index + 1) == '"') {
          value.append('"');
          index++;
        } else quoted = !quoted;
      } else if (character == ',' && !quoted) {
        values.add(value.toString().trim());
        value.setLength(0);
      } else value.append(character);
    }
    values.add(value.toString().trim());
    return values;
  }

  public Map<String, Object> importMappedForCurrentOrganization(Integer standardId, List<?> rows) {
    if (standardId == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "standard_id is required for mapped student import");
    }
    if (rows.isEmpty())
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "rows cannot be empty");
    try (var workbook = new XSSFWorkbook();
        var output = new ByteArrayOutputStream()) {
      List<String> orderedHeaders = mappedStudentHeaders(rows);
      writeMappedStudentRows(workbook.createSheet("Students"), rows, orderedHeaders);
      workbook.write(output);
      return importForCurrentOrganization(standardId, mappedWorkbookFile(output.toByteArray()));
    } catch (IOException exception) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Could not process mapped student rows");
    }
  }

  /** Collects spreadsheet columns in their first-seen order across all row objects. */
  private List<String> mappedStudentHeaders(List<?> rows) {
    LinkedHashSet<String> headers = new LinkedHashSet<>();
    for (Object value : rows) {
      if (!(value instanceof Map<?, ?> row)) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Each row must be an object");
      }
      row.keySet().forEach(key -> headers.add(String.valueOf(key)));
    }
    return new ArrayList<>(headers);
  }

  /** Writes mapped row values using the collected column order. */
  private void writeMappedStudentRows(
      org.apache.poi.ss.usermodel.Sheet sheet, List<?> rows, List<String> orderedHeaders) {
    Row header = sheet.createRow(0);
    for (int index = 0; index < orderedHeaders.size(); index++) {
      header.createCell(index).setCellValue(orderedHeaders.get(index));
    }
    for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
      Map<?, ?> values = (Map<?, ?>) rows.get(rowIndex);
      Row row = sheet.createRow(rowIndex + 1);
      for (int column = 0; column < orderedHeaders.size(); column++) {
        Object value = values.get(orderedHeaders.get(column));
        row.createCell(column).setCellValue(value == null ? "" : String.valueOf(value));
      }
    }
  }

  /** Adapts the generated workbook bytes to the MultipartFile interface used by the importer. */
  private MultipartFile mappedWorkbookFile(byte[] bytes) {
    return new MultipartFile() {
      public String getName() { return "file"; }
      public String getOriginalFilename() { return "mapped_students.xlsx"; }
      public String getContentType() {
        return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
      }
      public boolean isEmpty() { return bytes.length == 0; }
      public long getSize() { return bytes.length; }
      public byte[] getBytes() { return bytes.clone(); }
      public java.io.InputStream getInputStream() { return new ByteArrayInputStream(bytes); }
      public void transferTo(File destination) throws IOException {
        java.nio.file.Files.write(destination.toPath(), bytes);
      }
    };
  }

  private final OrganizationService organizationService;

  public byte[] template(Integer organizationId, Integer standardId) {
    Standard standard = findStandard(organizationId, standardId);
    return sampleWorkbookBytes(
        "Students",
        COLUMNS,
        List.of(
            "Rahul",
            "",
            "Sharma",
            "rahul.sharma@example.com",
            "9876543210",
            "",
            "2005-05-15",
            "MALE",
            "B+",
            "",
            "",
            "",
            "",
            "",
            "India",
            "",
            "",
            "",
            "",
            "",
            "",
            LocalDate.now().toString(),
            "",
            "",
            "",
            "ACTIVE"));
  }

  @Transactional(readOnly = true)
  public byte[] export(Integer organizationId, Integer standardId) {
    Standard standard = findStandard(organizationId, standardId);
    Integer yearId = standard.getAcademicYear() == null ? null : standard.getAcademicYear().getId();
    List<StudentStandard> mappings =
        yearId == null
            ? List.of()
            : studentStandardRepository.findAllByStandard_IdAndOrganization_IdAndAcademicYear_Id(
                standardId, organizationId, yearId);
    List<List<String>> rows =
        mappings.stream().map(StudentStandard::getStudent).map(this::studentRow).toList();
    List<String> headers = new ArrayList<>(COLUMNS);
    headers.addAll(List.of("class_name", "section", "stream"));
    rows =
        rows.stream()
            .map(
                row -> {
                  List<String> extended = new ArrayList<>(row);
                  extended.add(standard.getClassName());
                  extended.add(standard.getSection() == null ? "" : standard.getSection());
                  extended.add(standard.getStream() == null ? "" : standard.getStream());
                  return extended;
                })
            .toList();
    return workbookBytes("Students", headers, rows);
  }

  @Transactional(readOnly = true)
  public List<StudentStandardListItemDto> studentRecordsByStandard(
      Integer organizationId, Integer standardId, Integer academicYearId) {
    Standard standard = findStandard(organizationId, standardId);
    Integer yearId =
        academicYearId != null
            ? academicYearId
            : standard.getAcademicYear() == null ? null : standard.getAcademicYear().getId();
    if (yearId == null) return List.of();
    return studentStandardRepository
        .findAllByStandard_IdAndOrganization_IdAndAcademicYear_IdOrderByStudent_RollNumberAsc(
            standardId, organizationId, yearId)
        .stream()
        .map(StudentStandard::getStudent)
        .map(
            student -> new StudentStandardListItemDto(
                student.getId(), student.getFirstName(), student.getMiddleName(),
                student.getLastName(), student.getEmail(), student.getPhone(),
                student.getRollNumber(), student.getRegistrationNumber(), student.getAdmissionNumber(),
                student.getBloodGroup(), student.getGender(), student.getAddress(),
                student.getParentName(), student.getParentName(), "",
                student.getPhotoUrl() == null ? student.getProfileImage() : student.getPhotoUrl(),
                standard.getClassName(), standard.getSection(), standard.getStream(),
                student.getDateOfBirth(), student.getAdmissionDate(), student.getStatus()))
        .toList();
  }

  /** Converts fixed roster DTOs to flexible template data for report and ID-card providers. */
  public List<Map<String, Object>> studentsByStandard(
      Integer organizationId, Integer standardId, Integer academicYearId) {
    return studentRecordsByStandard(organizationId, standardId, academicYearId).stream()
        .map(this::studentTemplateData)
        .toList();
  }

  private Map<String, Object> studentTemplateData(StudentStandardListItemDto student) {
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("id", student.id());
    data.put("first_name", student.firstName());
    data.put("middle_name", student.middleName());
    data.put("last_name", student.lastName());
    data.put("email", student.email());
    data.put("phone", student.phone());
    data.put("roll_number", student.rollNumber());
    data.put("registration_number", student.registrationNumber());
    data.put("admission_number", student.admissionNumber());
    data.put("blood_group", student.bloodGroup());
    data.put("gender", student.gender());
    data.put("address", student.address());
    data.put("parent_name", student.parentName());
    data.put("father_name", student.fatherName());
    data.put("mother_name", student.motherName());
    data.put("photo_url", student.photoUrl());
    data.put("class_name", student.className());
    data.put("section", student.section());
    data.put("stream", student.stream());
    data.put("date_of_birth", student.dateOfBirth());
    data.put("admission_date", student.admissionDate());
    data.put("status", student.status());
    return data;
  }

  @Transactional
  public Map<String, Object> importStudents(
      Integer organizationId, Integer standardId, MultipartFile file) {
    Standard standard = findStandard(organizationId, standardId);
    if (file == null || file.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An Excel file is required");
    }
    if (standard.getAcademicYear() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Standard has no academic year");
    }
    Organization organization = organizationService.findActive(organizationId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found"));
    List<Map<String, Object>> errors = new ArrayList<>();
    List<Map<String, Object>> duplicates = new ArrayList<>();
    List<Student> pendingStudents = new ArrayList<>();
    Set<String> knownEmails = knownStudentEmails(organizationId);
    int totalRows = readStudentImportRows(
        file, organization, standard, knownEmails, pendingStudents, duplicates, errors);

    List<Student> savedStudents = studentRepository.saveAll(
        pendingStudents);
    saveStudentStandardMappings(savedStudents, standard, organization);
    List<Map<String, Object>> created = savedStudents.stream().map(this::createdStudentSummary).toList();
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("total_rows", totalRows);
    data.put("created_count", created.size());
    data.put("error_count", errors.size());
    data.put("duplicate_count", duplicates.size());
    data.put("warning_count", 0);
    data.put("created_students", created);
    data.put("errors", errors);
    data.put("warnings", List.of());
    data.put("skipped_duplicates", duplicates);
    return data;
  }

  /** Parses spreadsheet rows while keeping row-level validation errors in the import result. */
  private int readStudentImportRows(
      MultipartFile file,
      Organization organization,
      Standard standard,
      Set<String> knownEmails,
      List<Student> pendingStudents,
      List<Map<String, Object>> duplicates,
      List<Map<String, Object>> errors) {
    int totalRows = 0;
    try (var workbook = new XSSFWorkbook(file.getInputStream())) {
      var sheet = workbook.getNumberOfSheets() == 0 ? null : workbook.getSheetAt(0);
      if (sheet == null || sheet.getPhysicalNumberOfRows() < 2) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "The spreadsheet has no student rows");
      }
      DataFormatter formatter = new DataFormatter(Locale.ROOT);
      Row headerRow = sheet.getRow(sheet.getFirstRowNum());
      Map<String, Integer> indexes = studentImportColumnIndexes(headerRow, formatter);
      for (int rowNumber = headerRow.getRowNum() + 1;
          rowNumber <= sheet.getLastRowNum();
          rowNumber++) {
        Row row = sheet.getRow(rowNumber);
        if (row == null || isBlank(row, formatter)) continue;
        totalRows++;
        prepareStudentImportRow(
            row,
            rowNumber + 1,
            indexes,
            formatter,
            organization,
            standard,
            knownEmails,
            pendingStudents,
            duplicates,
            errors);
      }
      return totalRows;
    } catch (IOException exception) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Could not read the Excel file", exception);
    }
  }

  /** Reads the spreadsheet header into lowercase column names for row parsing. */
  private Map<String, Integer> studentImportColumnIndexes(Row headerRow, DataFormatter formatter) {
    Map<String, Integer> indexes = new LinkedHashMap<>();
    for (Cell cell : headerRow) {
      indexes.put(formatter.formatCellValue(cell).trim().toLowerCase(Locale.ROOT), cell.getColumnIndex());
    }
    return indexes;
  }

  /** Loads existing organization emails once and tracks duplicates within the current file too. */
  private Set<String> knownStudentEmails(Integer organizationId) {
    Set<String> emails = new HashSet<>();
    for (Student student : studentRepository.findAllByOrganization_Id(organizationId)) {
      if (student.getEmail() != null) emails.add(student.getEmail().toLowerCase(Locale.ROOT));
    }
    return emails;
  }

  /** Validates and converts one spreadsheet row, recording row errors without stopping the import. */
  private void prepareStudentImportRow(
      Row row,
      int spreadsheetRowNumber,
      Map<String, Integer> indexes,
      DataFormatter formatter,
      Organization organization,
      Standard standard,
      Set<String> knownEmails,
      List<Student> pendingStudents,
      List<Map<String, Object>> duplicates,
      List<Map<String, Object>> errors) {
    try {
      String firstName = cell(row, indexes, "first_name", formatter);
      String lastName = cell(row, indexes, "last_name", formatter);
      String phone = cell(row, indexes, "phone", formatter);
      if (firstName == null || lastName == null || phone == null) {
        throw new IllegalArgumentException("first_name, last_name and phone are required");
      }
      String email = cell(row, indexes, "email", formatter);
      if (email != null && knownEmails.contains(email.toLowerCase(Locale.ROOT))) {
        duplicates.add(Map.of("row", spreadsheetRowNumber, "email", email,
            "name", firstName + " " + lastName));
        return;
      }
      Student student = createStudentFromImportRow(
          row, indexes, formatter, organization, standard, firstName, lastName, phone, email);
      pendingStudents.add(student);
      if (email != null) knownEmails.add(email.toLowerCase(Locale.ROOT));
    } catch (RuntimeException exception) {
      errors.add(Map.of(
          "row", spreadsheetRowNumber,
          "error", exception.getMessage() == null ? "Invalid student row" : exception.getMessage()));
    }
  }

  /** Maps a validated row to a student entity without database access. */
  private Student createStudentFromImportRow(
      Row row,
      Map<String, Integer> indexes,
      DataFormatter formatter,
      Organization organization,
      Standard standard,
      String firstName,
      String lastName,
      String phone,
      String email) {
    Student student = new Student();
    student.setOrganization(organization);
    student.setFirstName(firstName);
    student.setMiddleName(cell(row, indexes, "middle_name", formatter));
    student.setLastName(lastName);
    student.setEmail(email);
    student.setPhone(phone);
    student.setAlternatePhone(cell(row, indexes, "alternate_phone", formatter));
    student.setDateOfBirth(parseDate(row, indexes, "date_of_birth", formatter));
    student.setGender(cell(row, indexes, "gender", formatter));
    student.setBloodGroup(cell(row, indexes, "blood_group", formatter));
    student.setAadharNumber(cell(row, indexes, "aadhar_number", formatter));
    student.setAddress(cell(row, indexes, "address", formatter));
    student.setCity(cell(row, indexes, "city", formatter));
    student.setState(cell(row, indexes, "state", formatter));
    student.setPostalCode(cell(row, indexes, "postal_code", formatter));
    student.setCountry(cell(row, indexes, "country", formatter));
    student.setParentName(cell(row, indexes, "parent_name", formatter));
    student.setParentPhone(cell(row, indexes, "parent_phone", formatter));
    student.setParentEmail(cell(row, indexes, "parent_email", formatter));
    student.setParentOccupation(cell(row, indexes, "parent_occupation", formatter));
    student.setRollNumber(cell(row, indexes, "roll_number", formatter));
    student.setRegistrationNumber(cell(row, indexes, "registration_number", formatter));
    student.setClassName(standard.getClassName());
    student.setSection(standard.getSection());
    student.setStream(standard.getStream());
    LocalDate admissionDate = parseDate(row, indexes, "admission_date", formatter);
    student.setAdmissionDate(admissionDate == null ? LocalDate.now() : admissionDate);
    student.setAdmissionNumber(cell(row, indexes, "admission_number", formatter));
    student.setEnrollmentId(cell(row, indexes, "enrollment_id", formatter));
    student.setRemarks(cell(row, indexes, "remarks", formatter));
    String status = cell(row, indexes, "status", formatter);
    student.setStatus(status == null ? "ACTIVE" : status.toUpperCase(Locale.ROOT));
    student.setCreatedAt(Instant.now());
    student.setUpdatedAt(Instant.now());
    return student;
  }

  /** Saves the class enrollment rows after the student batch has been persisted. */
  private void saveStudentStandardMappings(
      List<Student> students, Standard standard, Organization organization) {
    List<StudentStandard> mappings = students.stream().map(student -> {
      StudentStandard mapping = new StudentStandard();
      mapping.setStudent(student);
      mapping.setStandard(standard);
      mapping.setAcademicYear(standard.getAcademicYear());
      mapping.setOrganization(organization);
      mapping.setCreatedAt(Instant.now());
      mapping.setUpdatedAt(Instant.now());
      return mapping;
    }).toList();
    studentStandardRepository.saveAll(mappings);
  }

  private Map<String, Object> createdStudentSummary(Student student) {
    return Map.of(
        "id", student.getId(),
        "name", student.getFirstName() + " " + student.getLastName(),
        "roll_number", student.getRollNumber() == null ? "" : student.getRollNumber());
  }

  @Transactional(readOnly = true)
  private Standard findStandard(Integer organizationId, Integer standardId) {
    return standardRepository
        .findByIdAndOrganization_Id(standardId, organizationId)
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Standard not found or does not belong to your organization"));
  }

  private List<String> studentRow(Student student) {
    List<String> values = new ArrayList<>();
    values.add(student.getFirstName());
    values.add(student.getMiddleName());
    values.add(student.getLastName());
    values.add(student.getEmail());
    values.add(student.getPhone());
    values.add(student.getAlternatePhone());
    values.add(student.getDateOfBirth() == null ? null : student.getDateOfBirth().toString());
    values.add(student.getGender());
    values.add(student.getBloodGroup());
    values.add(student.getAadharNumber());
    values.add(student.getAddress());
    values.add(student.getCity());
    values.add(student.getState());
    values.add(student.getPostalCode());
    values.add(student.getCountry());
    values.add(student.getParentName());
    values.add(student.getParentPhone());
    values.add(student.getParentEmail());
    values.add(student.getParentOccupation());
    values.add(student.getRollNumber());
    values.add(student.getRegistrationNumber());
    values.add(student.getAdmissionDate() == null ? null : student.getAdmissionDate().toString());
    values.add(student.getAdmissionNumber());
    values.add(student.getEnrollmentId());
    values.add(student.getRemarks());
    values.add(student.getStatus());
    return values;
  }

  private byte[] sampleWorkbookBytes(String sheetName, List<String> headers, List<String> sample) {
    return workbookBytes(sheetName, headers, List.of(sample));
  }

  private byte[] workbookBytes(String sheetName, List<String> headers, List<List<String>> rows) {
    try (XSSFWorkbook workbook = new XSSFWorkbook();
        ByteArrayOutputStream output = new ByteArrayOutputStream()) {
      var sheet = workbook.createSheet(sheetName);
      Row header = sheet.createRow(0);
      for (int column = 0; column < headers.size(); column++) {
        header.createCell(column).setCellValue(headers.get(column));
        sheet.setColumnWidth(column, 18 * 256);
      }
      for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
        Row row = sheet.createRow(rowIndex + 1);
        List<String> values = rows.get(rowIndex);
        for (int column = 0; column < values.size(); column++) {
          String value = values.get(column);
          if (value != null) row.createCell(column).setCellValue(value);
        }
      }
      if (rows.size() == 1 && "Students".equals(sheetName) && headers.size() == COLUMNS.size()) {
        sheet.createFreezePane(0, 1);
      }
      workbook.write(output);
      return output.toByteArray();
    } catch (IOException exception) {
      throw new IllegalStateException("Could not create the student workbook", exception);
    }
  }

  private boolean isBlank(Row row, DataFormatter formatter) {
    for (Cell cell : row) {
      if (!formatter.formatCellValue(cell).isBlank()) return false;
    }
    return true;
  }

  private String cell(
      Row row, Map<String, Integer> indexes, String field, DataFormatter formatter) {
    Integer index = indexes.get(field);
    if (index == null) return null;
    Cell cell = row.getCell(index);
    if (cell == null) return null;
    String value = formatter.formatCellValue(cell).trim();
    return value.isEmpty() ? null : value;
  }

  private LocalDate parseDate(
      Row row, Map<String, Integer> indexes, String field, DataFormatter formatter) {
    Integer index = indexes.get(field);
    Cell cell = index == null ? null : row.getCell(index);
    if (cell != null && DateUtil.isCellDateFormatted(cell)) {
      return cell.getLocalDateTimeCellValue().toLocalDate();
    }
    String value = cell(row, indexes, field, formatter);
    if (value == null) return null;
    try {
      return LocalDate.parse(value);
    } catch (DateTimeParseException exception) {
      throw new IllegalArgumentException(field + " must use yyyy-MM-dd format");
    }
  }
}
