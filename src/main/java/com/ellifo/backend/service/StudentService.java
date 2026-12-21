package com.ellifo.backend.service;

import com.ellifo.backend.dto.StudentListResponseDto;
import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.Student;
import com.ellifo.backend.entity.StudentStandard;
import com.ellifo.backend.repository.StandardRepository;
import com.ellifo.backend.repository.StudentStandardRepository;
import org.springframework.web.multipart.MultipartFile;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import com.ellifo.backend.repository.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class StudentService {
    private final StudentRepository studentRepository;
    private final StudentImportExportService importExportService;
    private final StudentStandardRepository studentStandardRepository;
    private final StandardRepository standardRepository;
    private final OrganizationService organizationService;
    private final AcademicYearService academicYearService;
    private final OrganizationAssetStorageService assetStorageService;

    @Transactional(readOnly = true)
    public ApiResponseDto<List<Map<String, Object>>> listByOrganization(Integer organizationId) {
        var data = studentRepository.findAllByOrganization_Id(organizationId).stream().map(student -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", student.getId());
            item.put("first_name", student.getFirstName());
            item.put("middle_name", student.getMiddleName());
            item.put("last_name", student.getLastName());
            item.put("email", student.getEmail());
            item.put("phone", student.getPhone());
            item.put("date_of_birth", student.getDateOfBirth());
            item.put("gender", student.getGender());
            item.put("class_name", student.getClassName());
            item.put("section", student.getSection());
            item.put("stream", student.getStream());
            item.put("admission_date", student.getAdmissionDate());
            item.put("organization_id", organizationId);
            item.put("status", student.getStatus());
            item.put("is_active", student.getActive());
            return item;
        }).toList();
        return ApiResponseDto.success("Students retrieved successfully", data).withExtra("count", data.size());
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<List<Map<String, Object>>> listByStandard(Integer organizationId,
            Map<String, Object> request) {
        Integer standardId = integer(request.get("standard_id"));
        if (standardId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "standard_id is required");
        }
        Integer academicYearId = integer(request.get("academic_year_id"));
        List<Map<String, Object>> data = importExportService.studentsByStandard(organizationId, standardId,
                academicYearId);
        return ApiResponseDto.success("Students retrieved successfully", data).withExtra("count", data.size());
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<Map<String, Object>> getById(Integer organizationId, Integer id) {
        return ApiResponseDto.success("Student retrieved successfully", studentMap(requireStudent(organizationId, id)));
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<Map<String, Object>> getByEmail(Integer organizationId, String email) {
        Student student = studentRepository.findFirstByOrganization_IdAndEmailIgnoreCase(organizationId, email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
        return ApiResponseDto.success("Student retrieved successfully", studentMap(student));
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<Map<String, Object>> getByRollNumber(Integer organizationId, String rollNumber) {
        Student student = studentRepository
                .findFirstByOrganization_IdAndRollNumberIgnoreCase(organizationId, rollNumber)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
        return ApiResponseDto.success("Student retrieved successfully", studentMap(student));
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<List<Map<String, Object>>> search(Integer organizationId, String query) {
        if (query == null || query.isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Search query is required");
        String needle = query.trim().toLowerCase(Locale.ROOT);
        List<Map<String, Object>> results = studentRepository.findAllByOrganization_Id(organizationId).stream()
                .filter(student -> java.util.stream.Stream
                        .of(student.getFirstName(), student.getLastName(), student.getEmail(),
                                student.getPhone(), student.getRollNumber(), student.getAdmissionNumber())
                        .filter(java.util.Objects::nonNull)
                        .anyMatch(value -> value.toLowerCase(Locale.ROOT).contains(needle)))
                .map(this::studentMap).toList();
        return ApiResponseDto.success("Students search completed", results).withExtra("count", results.size());
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<List<Map<String, Object>>> byStatus(Integer organizationId, String status) {
        List<Map<String, Object>> results = studentRepository.findAllByOrganization_IdAndStatusIgnoreCase(
                organizationId, status).stream().map(this::studentMap).toList();
        return ApiResponseDto.success("Students retrieved successfully", results).withExtra("count", results.size());
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<Map<String, Object>> activeCount(Integer organizationId) {
        long count = studentRepository.countByOrganization_IdAndStatus(organizationId, "ACTIVE");
        return ApiResponseDto.success("Active students count retrieved", Map.of("count", count));
    }

    @Transactional(readOnly = true)
    public Integer currentStandardId(Integer organizationId) {
        Integer yearId = organizationService.currentAcademicYearId(organizationId);
        if (yearId == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No active academic year found");
        return standardRepository.findAllByOrganization_IdAndAcademicYear_Id(organizationId, yearId).stream()
                .map(com.ellifo.backend.entity.Standard::getId).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "No standard is configured for the current academic year"));
    }

    @Transactional
    public ApiResponseDto<Map<String, Object>> uploadPhoto(Integer organizationId, Integer id, MultipartFile file) {
        Student student = requireStudent(organizationId, id);
        if (file == null || file.isEmpty())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No file uploaded");
        if (file.getSize() > 5L * 1024 * 1024)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Photo must be 5 MB or smaller");
        String filename = assetStorageService.store(organizationId, "student-" + id, file);
        String url = "/api/students/" + id + "/photo/" + filename;
        student.setProfileImage(url);
        student.setPhotoUrl(url);
        student.setUpdatedAt(Instant.now());
        studentRepository.save(student);
        return ApiResponseDto.success("Photo uploaded successfully", Map.of("url", url));
    }

    @Transactional(readOnly = true)
    public org.springframework.core.io.Resource photo(Integer organizationId, Integer id, String filename) {
        requireStudent(organizationId, id);
        return assetStorageService.load(organizationId, "student-" + id, filename);
    }

    @Transactional
    public ApiResponseDto<Map<String, Object>> create(Integer organizationId, Map<String, Object> input) {
        Student student = new Student();
        student.setOrganization(organizationService.findActive(organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found")));
        applyFields(student, input);
        if (student.getFirstName() == null || student.getLastName() == null || student.getPhone() == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "first_name, last_name, and phone are required");
        if (student.getAdmissionDate() == null)
            student.setAdmissionDate(LocalDate.now());
        student.setStatus(student.getStatus() == null ? "ACTIVE" : student.getStatus());
        student.setActive(!"LEFT".equalsIgnoreCase(student.getStatus()));
        student.setCreatedAt(Instant.now());
        student.setUpdatedAt(Instant.now());
        return ApiResponseDto.success("Student created successfully", studentMap(studentRepository.save(student)));
    }

    @Transactional
    public ApiResponseDto<Map<String, Object>> update(Integer organizationId, Integer id, Map<String, Object> input) {
        Student student = requireStudent(organizationId, id);
        applyFields(student, input);
        student.setUpdatedAt(Instant.now());
        return ApiResponseDto.success("Student updated successfully", studentMap(studentRepository.save(student)));
    }

    @Transactional
    public ApiResponseDto<Map<String, Object>> markLeft(Integer organizationId, Integer id, LocalDate leavingDate,
            String reason) {
        Student student = requireStudent(organizationId, id);
        if (student.getExtraData() == null)
            student.setExtraData(new LinkedHashMap<>());
        student.getExtraData().put("leaving_date", leavingDate.toString());
        if (reason != null)
            student.getExtraData().put("leaving_reason", reason);
        student.setStatus("LEFT");
        student.setActive(false);
        student.setUpdatedAt(Instant.now());
        return ApiResponseDto.success("Student marked as left", studentMap(studentRepository.save(student)));
    }

    @Transactional
    public ApiResponseDto<Map<String, Object>> delete(Integer organizationId, Integer id) {
        Student student = requireStudent(organizationId, id);
        studentStandardRepository.deleteAllByOrganization_IdAndStudent_Id(organizationId, id);
        studentRepository.delete(student);
        return ApiResponseDto.success("Student deleted successfully", Map.of("id", id));
    }

    @Transactional
    public ApiResponseDto<Map<String, Object>> moveClass(Integer organizationId, Integer studentId,
            Integer newStandardId) {
        Integer yearId = organizationService.currentAcademicYearId(organizationId);
        if (yearId == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No active academic year found");
        Student student = requireStudent(organizationId, studentId);
        var target = standardRepository.findByIdAndOrganization_Id(newStandardId, organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Target standard not found"));
        StudentStandard old = studentStandardRepository.findByStudent_IdAndOrganization_IdAndAcademicYear_Id(
                studentId, organizationId, yearId).orElse(null);
        if (old != null && old.getStandard().getId().equals(newStandardId))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Student is already assigned to this standard");
        Map<String, Object> previous = old == null ? null : standardMap(old.getStandard());
        if (old != null)
            studentStandardRepository.delete(old);
        StudentStandard mapping = new StudentStandard();
        mapping.setStudent(student);
        mapping.setStandard(target);
        mapping.setAcademicYear(academicYearService.findInOrganization(yearId, organizationId).orElseThrow());
        mapping.setOrganization(student.getOrganization());
        mapping.setCreatedAt(Instant.now());
        mapping.setUpdatedAt(Instant.now());
        studentStandardRepository.save(mapping);
        student.setClassName(target.getClassName());
        student.setSection(target.getSection());
        student.setStream(target.getStream());
        student.setUpdatedAt(Instant.now());
        studentRepository.save(student);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("student_id", studentId);
        data.put("student_name", student.getFirstName() + " " + student.getLastName());
        data.put("academic_year_id", yearId);
        data.put("previous_standard", previous);
        data.put("new_standard", standardMap(target));
        data.put("mapping_id", mapping.getId());
        return ApiResponseDto.success("Student moved to class successfully", data);
    }

    @Transactional
    public ApiResponseDto<Map<String, Object>> moveClassBulk(Integer organizationId, List<?> studentIds,
            Integer newStandardId) {
        if (studentIds == null || studentIds.isEmpty() || newStandardId == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "student_ids and new_standard_id are required");
        List<Map<String, Object>> moved = new ArrayList<>(), failed = new ArrayList<>();
        for (Object value : studentIds) {
            Integer id = integer(value);
            try {
                moved.add(moveClass(organizationId, id, newStandardId).data());
            } catch (RuntimeException exception) {
                failed.add(Map.of("student_id", value, "reason",
                        exception.getMessage() == null ? "Could not move student" : exception.getMessage()));
            }
        }
        return ApiResponseDto.success("Bulk student class move completed",
                Map.of("moved", moved, "failed", failed, "moved_count", moved.size(), "failed_count", failed.size()));
    }

    private Student requireStudent(Integer organizationId, Integer id) {
        return studentRepository.findByIdAndOrganization_Id(id, organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
    }

    private Map<String, Object> studentMap(Student student) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", student.getId());
        item.put("first_name", student.getFirstName());
        item.put("middle_name", student.getMiddleName());
        item.put("last_name", student.getLastName());
        item.put("email", student.getEmail());
        item.put("phone", student.getPhone());
        item.put("alternate_phone", student.getAlternatePhone());
        item.put("date_of_birth", student.getDateOfBirth());
        item.put("gender", student.getGender());
        item.put("blood_group", student.getBloodGroup());
        item.put("address", student.getAddress());
        item.put("city", student.getCity());
        item.put("state", student.getState());
        item.put("postal_code", student.getPostalCode());
        item.put("country", student.getCountry());
        item.put("parent_name", student.getParentName());
        item.put("parent_phone", student.getParentPhone());
        item.put("parent_email", student.getParentEmail());
        item.put("roll_number", student.getRollNumber());
        item.put("registration_number", student.getRegistrationNumber());
        item.put("class_name", student.getClassName());
        item.put("section", student.getSection());
        item.put("stream", student.getStream());
        item.put("admission_date", student.getAdmissionDate());
        item.put("admission_number", student.getAdmissionNumber());
        item.put("enrollment_id", student.getEnrollmentId());
        item.put("photo_url", student.getPhotoUrl());
        item.put("profile_image", student.getProfileImage());
        item.put("remarks", student.getRemarks());
        item.put("status", student.getStatus());
        item.put("is_active", student.getActive());
        item.put("organization_id", student.getOrganization().getId());
        item.put("extra_data", student.getExtraData());
        return item;
    }

    private Map<String, Object> standardMap(com.ellifo.backend.entity.Standard standard) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", standard.getId());
        item.put("class_name", standard.getClassName());
        item.put("section", standard.getSection());
        item.put("stream", standard.getStream());
        return item;
    }

    private void applyFields(Student s, Map<String, Object> data) {
        setText(data, "first_name", s::setFirstName);
        setText(data, "middle_name", s::setMiddleName);
        setText(data, "last_name", s::setLastName);
        setText(data, "email", s::setEmail);
        setText(data, "phone", s::setPhone);
        setText(data, "alternate_phone", s::setAlternatePhone);
        setText(data, "gender", s::setGender);
        setText(data, "blood_group", s::setBloodGroup);
        setText(data, "address", s::setAddress);
        setText(data, "city", s::setCity);
        setText(data, "state", s::setState);
        setText(data, "postal_code", s::setPostalCode);
        setText(data, "country", s::setCountry);
        setText(data, "parent_name", s::setParentName);
        setText(data, "parent_phone", s::setParentPhone);
        setText(data, "parent_email", s::setParentEmail);
        setText(data, "parent_occupation", s::setParentOccupation);
        setText(data, "roll_number", s::setRollNumber);
        setText(data, "registration_number", s::setRegistrationNumber);
        setText(data, "class_name", s::setClassName);
        setText(data, "section", s::setSection);
        setText(data, "stream", s::setStream);
        setText(data, "admission_number", s::setAdmissionNumber);
        setText(data, "enrollment_id", s::setEnrollmentId);
        setText(data, "remarks", s::setRemarks);
        setText(data, "status", s::setStatus);
        if (data.get("date_of_birth") instanceof String v && !v.isBlank())
            s.setDateOfBirth(LocalDate.parse(v));
        if (data.get("admission_date") instanceof String v && !v.isBlank())
            s.setAdmissionDate(LocalDate.parse(v));
    }

    private void setText(Map<String, Object> data, String key, java.util.function.Consumer<String> setter) {
        Object value = data.get(key);
        if (value instanceof String text)
            setter.accept(text.trim());
    }

    private Integer integer(Object value) {
        if (value instanceof Number number)
            return number.intValue();
        try {
            return value == null ? null : Integer.valueOf(value.toString());
        } catch (NumberFormatException exception) {
            return null;
        }
    }
}
