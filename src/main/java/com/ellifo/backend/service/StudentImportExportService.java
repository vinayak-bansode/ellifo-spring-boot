package com.ellifo.backend.service;

import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.Standard;
import com.ellifo.backend.entity.Student;
import com.ellifo.backend.entity.StudentStandard;
import com.ellifo.backend.repository.StandardRepository;
import com.ellifo.backend.repository.StudentRepository;
import com.ellifo.backend.repository.StudentStandardRepository;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayOutputStream;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.LinkedHashSet;

@Service
@RequiredArgsConstructor
public class StudentImportExportService {
    private static final List<String> COLUMNS = List.of(
            "first_name", "middle_name", "last_name", "email", "phone", "alternate_phone",
            "date_of_birth", "gender", "blood_group", "aadhar_number", "address", "city",
            "state", "postal_code", "country", "parent_name", "parent_phone", "parent_email",
            "parent_occupation", "roll_number", "registration_number", "admission_date",
            "admission_number", "enrollment_id", "remarks", "status");

    private final StandardRepository standardRepository;
    private final StudentRepository studentRepository;
    private final StudentStandardRepository studentStandardRepository;
    private final CurrentUserService currentUserService;

    public byte[] templateForCurrentOrganization(Integer standardId) {
        return template(currentUserService.organizationId(), standardId);
    }

    public byte[] templateForCurrentOrganization() {
        return sampleWorkbookBytes("Students", COLUMNS, List.of(
                "Rahul", "", "Sharma", "rahul.sharma@example.com", "9876543210", "", "2005-05-15",
                "MALE", "B+", "", "", "", "", "", "India", "", "", "", "", "", "",
                LocalDate.now().toString(), "", "", "", "ACTIVE"));
    }

    public byte[] exportForCurrentOrganization(Integer standardId) {
        return export(currentUserService.organizationId(), standardId);
    }

    public Map<String, Object> importForCurrentOrganization(Integer standardId, MultipartFile file) {
        return importStudents(currentUserService.organizationId(), standardId, file);
    }

    public Map<String, Object> previewForCurrentOrganization(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An Excel file is required");
        }
        try (var workbook = new XSSFWorkbook(file.getInputStream())) {
            var sheet = workbook.getNumberOfSheets() == 0 ? null : workbook.getSheetAt(0);
            if (sheet == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The spreadsheet is empty");
            DataFormatter formatter = new DataFormatter(Locale.ROOT);
            Row headerRow = sheet.getRow(sheet.getFirstRowNum());
            if (headerRow == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The spreadsheet has no header row");
            List<String> headers = new ArrayList<>();
            for (Cell cell : headerRow) headers.add(formatter.formatCellValue(cell).trim());
            List<List<String>> rows = new ArrayList<>();
            int totalRows = 0;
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
            Map<String, Object> preview = new LinkedHashMap<>();
            preview.put("sheet", sheet.getSheetName());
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

    public Map<String, Object> importMappedForCurrentOrganization(Integer standardId, List<?> rows) {
        if (standardId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "standard_id is required for mapped student import");
        }
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "rows cannot be empty");
        LinkedHashSet<String> headers = new LinkedHashSet<>();
        for (Object value : rows) {
            if (!(value instanceof Map<?, ?> row)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Each row must be an object");
            }
            row.keySet().forEach(key -> headers.add(String.valueOf(key)));
        }
        try (var workbook = new XSSFWorkbook(); var output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("Students");
            var header = sheet.createRow(0);
            List<String> orderedHeaders = new ArrayList<>(headers);
            for (int index = 0; index < orderedHeaders.size(); index++) header.createCell(index).setCellValue(orderedHeaders.get(index));
            for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
                Map<?, ?> values = (Map<?, ?>) rows.get(rowIndex);
                Row row = sheet.createRow(rowIndex + 1);
                for (int column = 0; column < orderedHeaders.size(); column++) {
                    Object value = values.get(orderedHeaders.get(column));
                    row.createCell(column).setCellValue(value == null ? "" : String.valueOf(value));
                }
            }
            workbook.write(output);
            byte[] bytes = output.toByteArray();
            MultipartFile file = new MultipartFile() {
                public String getName() { return "file"; }
                public String getOriginalFilename() { return "mapped_students.xlsx"; }
                public String getContentType() { return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"; }
                public boolean isEmpty() { return bytes.length == 0; }
                public long getSize() { return bytes.length; }
                public byte[] getBytes() { return bytes.clone(); }
                public java.io.InputStream getInputStream() { return new ByteArrayInputStream(bytes); }
                public void transferTo(File destination) throws IOException { java.nio.file.Files.write(destination.toPath(), bytes); }
            };
            return importForCurrentOrganization(standardId, file);
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not process mapped student rows");
        }
    }

    private final OrganizationService organizationService;

    public byte[] template(Integer organizationId, Integer standardId) {
        Standard standard = findStandard(organizationId, standardId);
        return sampleWorkbookBytes("Students", COLUMNS, List.of(
                "Rahul", "", "Sharma", "rahul.sharma@example.com", "9876543210", "",
                "2005-05-15", "MALE", "B+", "", "", "", "", "", "India", "",
                "", "", "", "", "", LocalDate.now().toString(), "", "", "", "ACTIVE"));
    }

    @Transactional(readOnly = true)
    public byte[] export(Integer organizationId, Integer standardId) {
        Standard standard = findStandard(organizationId, standardId);
        Integer yearId = standard.getAcademicYear() == null ? null : standard.getAcademicYear().getId();
        List<StudentStandard> mappings = yearId == null ? List.of()
                : studentStandardRepository.findAllByStandard_IdAndOrganization_IdAndAcademicYear_Id(
                        standardId, organizationId, yearId);
        List<List<String>> rows = mappings.stream()
                .map(StudentStandard::getStudent)
                .map(this::studentRow)
                .toList();
        List<String> headers = new ArrayList<>(COLUMNS);
        headers.addAll(List.of("class_name", "section", "stream"));
        rows = rows.stream().map(row -> {
            List<String> extended = new ArrayList<>(row);
            extended.add(standard.getClassName());
            extended.add(standard.getSection() == null ? "" : standard.getSection());
            extended.add(standard.getStream() == null ? "" : standard.getStream());
            return extended;
        }).toList();
        return workbookBytes("Students", headers, rows);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> studentsByStandard(Integer organizationId, Integer standardId,
            Integer academicYearId) {
        Standard standard = findStandard(organizationId, standardId);
        Integer yearId = academicYearId != null
                ? academicYearId
                : standard.getAcademicYear() == null ? null : standard.getAcademicYear().getId();
        if (yearId == null)
            return List.of();
        return studentStandardRepository.findAllByStandard_IdAndOrganization_IdAndAcademicYear_Id(
                standardId, organizationId, yearId)
                .stream()
                .map(StudentStandard::getStudent)
                .map(student -> {
                    Map<String, Object> data = new LinkedHashMap<>();
                    data.put("id", student.getId());
                    data.put("first_name", student.getFirstName());
                    data.put("middle_name", student.getMiddleName());
                    data.put("last_name", student.getLastName());
                    data.put("email", student.getEmail());
                    data.put("phone", student.getPhone());
                    data.put("roll_number", student.getRollNumber());
                    data.put("registration_number", student.getRegistrationNumber());
                    data.put("admission_number", student.getAdmissionNumber());
                    data.put("blood_group", student.getBloodGroup());
                    data.put("gender", student.getGender());
                    data.put("address", student.getAddress());
                    data.put("parent_name", student.getParentName());
                    data.put("father_name", student.getParentName());
                    data.put("mother_name", "");
                    data.put("photo_url", student.getPhotoUrl() == null
                            ? student.getProfileImage()
                            : student.getPhotoUrl());
                    data.put("class_name", standard.getClassName());
                    data.put("section", standard.getSection());
                    data.put("stream", standard.getStream());
                    data.put("date_of_birth", student.getDateOfBirth());
                    data.put("admission_date", student.getAdmissionDate());
                    data.put("status", student.getStatus());
                    return data;
                }).toList();
    }

    @Transactional
    public Map<String, Object> importStudents(Integer organizationId, Integer standardId, MultipartFile file) {
        Standard standard = findStandard(organizationId, standardId);
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An Excel file is required");
        }
        if (standard.getAcademicYear() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Standard has no academic year");
        }

        List<Map<String, Object>> errors = new ArrayList<>();
        List<Map<String, Object>> duplicates = new ArrayList<>();
        List<Map<String, Object>> created = new ArrayList<>();
        int totalRows = 0;

        try (var workbook = new XSSFWorkbook(file.getInputStream())) {
            var sheet = workbook.getNumberOfSheets() == 0 ? null : workbook.getSheetAt(0);
            if (sheet == null || sheet.getPhysicalNumberOfRows() < 2) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The spreadsheet has no student rows");
            }

            DataFormatter formatter = new DataFormatter(Locale.ROOT);
            Row headerRow = sheet.getRow(sheet.getFirstRowNum());
            Map<String, Integer> indexes = new LinkedHashMap<>();
            for (Cell cell : headerRow) {
                indexes.put(formatter.formatCellValue(cell).trim().toLowerCase(Locale.ROOT), cell.getColumnIndex());
            }

            for (int rowNumber = headerRow.getRowNum() + 1; rowNumber <= sheet.getLastRowNum(); rowNumber++) {
                Row row = sheet.getRow(rowNumber);
                if (row == null || isBlank(row, formatter))
                    continue;
                totalRows++;
                try {
                    String firstName = cell(row, indexes, "first_name", formatter);
                    String lastName = cell(row, indexes, "last_name", formatter);
                    String phone = cell(row, indexes, "phone", formatter);
                    if (firstName == null || lastName == null || phone == null) {
                        throw new IllegalArgumentException("first_name, last_name and phone are required");
                    }

                    String email = cell(row, indexes, "email", formatter);
                    if (email != null && studentRepository.findFirstByOrganization_IdAndEmailIgnoreCase(
                            organizationId, email).isPresent()) {
                        duplicates.add(Map.of("row", rowNumber + 1, "email", email,
                                "name", firstName + " " + lastName));
                        continue;
                    }

                    Student student = new Student();
                    student.setOrganization(organizationService.findActive(organizationId)
                            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                                    "Organization not found")));
                    student.setFirstName(firstName);
                    student.setMiddleName(cell(row, indexes, "middle_name", formatter));
                    student.setLastName(lastName);
                    student.setEmail(email);
                    student.setPhone(phone);
                    student.setAlternatePhone(cell(row, indexes, "alternate_phone", formatter));
                    student.setDateOfBirth(date(row, indexes, "date_of_birth", formatter));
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
                    student.setAdmissionDate(date(row, indexes, "admission_date", formatter) == null
                            ? LocalDate.now()
                            : date(row, indexes, "admission_date", formatter));
                    student.setAdmissionNumber(cell(row, indexes, "admission_number", formatter));
                    student.setEnrollmentId(cell(row, indexes, "enrollment_id", formatter));
                    student.setRemarks(cell(row, indexes, "remarks", formatter));
                    student.setStatus(cell(row, indexes, "status", formatter) == null
                            ? "ACTIVE"
                            : cell(row, indexes, "status", formatter).toUpperCase(Locale.ROOT));
                    student.setCreatedAt(Instant.now());
                    student.setUpdatedAt(Instant.now());
                    student = studentRepository.save(student);

                    StudentStandard mapping = new StudentStandard();
                    mapping.setStudent(student);
                    mapping.setStandard(standard);
                    mapping.setAcademicYear(standard.getAcademicYear());
                    mapping.setOrganization(student.getOrganization());
                    mapping.setCreatedAt(Instant.now());
                    mapping.setUpdatedAt(Instant.now());
                    studentStandardRepository.save(mapping);

                    created.add(Map.of("id", student.getId(), "name", firstName + " " + lastName,
                            "roll_number", student.getRollNumber() == null ? "" : student.getRollNumber()));
                } catch (RuntimeException exception) {
                    errors.add(Map.of("row", rowNumber + 1, "error", exception.getMessage() == null
                            ? "Invalid student row"
                            : exception.getMessage()));
                }
            }
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read the Excel file");
        }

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

    @Transactional(readOnly = true)
    private Standard findStandard(Integer organizationId, Integer standardId) {
        return standardRepository.findByIdAndOrganization_Id(standardId, organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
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
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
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
                    if (value != null)
                        row.createCell(column).setCellValue(value);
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
            if (!formatter.formatCellValue(cell).isBlank())
                return false;
        }
        return true;
    }

    private String cell(Row row, Map<String, Integer> indexes, String field, DataFormatter formatter) {
        Integer index = indexes.get(field);
        if (index == null)
            return null;
        Cell cell = row.getCell(index);
        if (cell == null)
            return null;
        String value = formatter.formatCellValue(cell).trim();
        return value.isEmpty() ? null : value;
    }

    private LocalDate date(Row row, Map<String, Integer> indexes, String field, DataFormatter formatter) {
        Integer index = indexes.get(field);
        Cell cell = index == null ? null : row.getCell(index);
        if (cell != null && DateUtil.isCellDateFormatted(cell)) {
            return cell.getLocalDateTimeCellValue().toLocalDate();
        }
        String value = cell(row, indexes, field, formatter);
        if (value == null)
            return null;
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException(field + " must use yyyy-MM-dd format");
        }
    }
}
