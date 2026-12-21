package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.Subject;
import com.ellifo.backend.entity.StudentSubject;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.repository.SubjectRepository;
import com.ellifo.backend.repository.StudentSubjectRepository;
import com.ellifo.backend.repository.TeacherStandardSubjectRepository;
import com.ellifo.backend.repository.StudentStandardRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class SubjectService {
    private final SubjectRepository subjectRepository;
    private final StudentSubjectRepository studentSubjectRepository;
    private final TeacherStandardSubjectRepository teacherStandardSubjectRepository;
    private final StudentStandardRepository studentStandardRepository;
    private final CurrentUserService currentUserService;
    private final OrganizationService organizationService;
    private final StandardService standardService;

    public Subject requireInOrganization(Integer subjectId, Integer organizationId) {
        return subjectRepository.findByIdAndOrganization_Id(subjectId, organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subject not found"));
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<?> listByOrganization(Integer organizationId) {
        Integer academicYearId = organizationService.currentAcademicYearId(organizationId);
        if (academicYearId == null)
            return ApiResponseDto.success(java.util.List.of());
        var data = subjectRepository.findAllByOrganization_IdAndAcademicYear_Id(
                organizationId, academicYearId).stream().map(subject -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", subject.getId());
                    item.put("organization_id", organizationId);
                    item.put("standard_id", subject.getStandard() == null ? null : subject.getStandard().getId());
                    item.put("academic_year_id",
                            subject.getAcademicYear() == null ? null : subject.getAcademicYear().getId());
                    item.put("name", subject.getName());
                    item.put("code", subject.getCode());
                    item.put("description", subject.getDescription());
                    item.put("is_active", subject.isActive());
                    item.put("is_elective", subject.isElective());
                    return item;
                }).toList();
        return ApiResponseDto.success(data);
    }

    @RequiresPermission("ADD_SUBJECT")
    @Transactional
    public ApiResponseDto<Map<String, Object>> create(Map<String, Object> input) {
        Integer organizationId = currentUserService.organizationId();
        String name = value(input, "name");
        if (name == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name is required");

        Integer standardId = integer(input.get("standard_id"));
        var standard = standardId == null ? null : standardService.requireInOrganization(standardId, organizationId);
        Integer yearId = integer(input.get("academic_year_id"));
        if (yearId == null)
            yearId = organizationService.currentAcademicYearId(organizationId);
        if (yearId == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Set up an academic year first");

        Subject subject = new Subject();
        subject.setOrganization(organizationService.findActive(organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found")));
        subject.setStandard(standard);
        subject.setAcademicYear(organizationService.findAcademicYear(yearId, organizationId));
        subject.setName(name);
        subject.setCode(value(input, "code"));
        subject.setDescription(value(input, "description"));
        subject.setActive(booleanValue(input.get("is_active"), true));
        subject.setElective(booleanValue(input.get("is_elective"), false));
        subject.setCreatedAt(Instant.now());
        subject.setUpdatedAt(Instant.now());
        subject = subjectRepository.save(subject);
        return ApiResponseDto.success("Subject created", toMap(subject));
    }

    @RequiresPermission("ADD_SUBJECT")
    @Transactional
    public ApiResponseDto<Map<String, Object>> copyToStandard(Map<String, Object> input) {
        Integer organizationId = currentUserService.organizationId();
        Integer fromStandardId = integer(input.get("from_standard_id"));
        Integer toStandardId = integer(input.get("to_standard_id"));
        if (fromStandardId == null || toStandardId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "from_standard_id and to_standard_id are required");
        }
        if (fromStandardId.equals(toStandardId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Source and target classes must be different");
        }
        Integer academicYearId = organizationService.currentAcademicYearId(organizationId);
        if (academicYearId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Set up an academic year first");
        }
        var sourceStandard = standardService.requireInOrganization(fromStandardId, organizationId);
        var targetStandard = standardService.requireInOrganization(toStandardId, organizationId);
        if (sourceStandard.getAcademicYear() == null || targetStandard.getAcademicYear() == null
                || !academicYearId.equals(sourceStandard.getAcademicYear().getId())
                || !academicYearId.equals(targetStandard.getAcademicYear().getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found in the current academic year");
        }
        var sourceSubjects = subjectRepository.findAllByOrganization_IdAndStandard_IdAndAcademicYear_Id(
                organizationId, fromStandardId, academicYearId);
        Set<String> existingNames = new HashSet<>(subjectRepository
                .findAllByOrganization_IdAndStandard_IdAndAcademicYear_Id(
                        organizationId, toStandardId, academicYearId)
                .stream()
                .map(subject -> subject.getName().trim().toLowerCase())
                .toList());
        int createdCount = 0;
        int skippedCount = 0;
        for (Subject source : sourceSubjects) {
            String normalizedName = source.getName().trim().toLowerCase();
            if (!existingNames.add(normalizedName)) {
                skippedCount++;
                continue;
            }
            Subject copy = new Subject();
            copy.setOrganization(source.getOrganization());
            copy.setStandard(targetStandard);
            copy.setAcademicYear(source.getAcademicYear());
            copy.setName(source.getName());
            copy.setCode(source.getCode());
            copy.setDescription(source.getDescription());
            copy.setActive(source.isActive());
            copy.setElective(source.isElective());
            copy.setCreatedAt(Instant.now());
            copy.setUpdatedAt(Instant.now());
            subjectRepository.save(copy);
            createdCount++;
        }
        return ApiResponseDto.success("Subjects copied", Map.of(
                "created_count", createdCount,
                "skipped_count", skippedCount));
    }

    @RequiresPermission("EDIT_SUBJECT")
    @Transactional
    public ApiResponseDto<Map<String, Object>> update(Integer subjectId, Map<String, Object> input) {
        Integer organizationId = currentUserService.organizationId();
        Subject subject = requireInOrganization(subjectId, organizationId);
        String name = value(input, "name");
        if (name == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name is required");
        Integer standardId = integer(input.get("standard_id"));
        var standard = standardId == null ? null : standardService.requireInOrganization(standardId, organizationId);
        subject.setStandard(standard);
        subject.setName(name);
        subject.setCode(value(input, "code"));
        subject.setDescription(value(input, "description"));
        subject.setActive(booleanValue(input.get("is_active"), subject.isActive()));
        subject.setElective(booleanValue(input.get("is_elective"), subject.isElective()));
        Integer yearId = integer(input.get("academic_year_id"));
        if (yearId != null)
            subject.setAcademicYear(organizationService.findAcademicYear(yearId, organizationId));
        subject.setUpdatedAt(Instant.now());
        return ApiResponseDto.success("Subject updated", toMap(subject));
    }

    @RequiresPermission("DELETE_SUBJECT")
    @Transactional
    public ApiResponseDto<Map<String, Object>> delete(Integer subjectId) {
        Integer organizationId = currentUserService.organizationId();
        Subject subject = requireInOrganization(subjectId, organizationId);
        studentSubjectRepository.deleteAllByOrganization_IdAndSubject_IdIn(organizationId,
                java.util.List.of(subjectId));
        teacherStandardSubjectRepository.deleteAllByOrganization_IdAndSubject_IdIn(
                organizationId, java.util.List.of(subjectId));
        subjectRepository.delete(subject);
        return ApiResponseDto.success("Subject deleted", Map.of());
    }

    @RequiresPermission("EDIT_SUBJECT")
    @Transactional(readOnly = true)
    public ApiResponseDto<Map<String, Object>> electiveStudents(Integer subjectId) {
        Integer organizationId = currentUserService.organizationId();
        Integer academicYearId = organizationService.currentAcademicYearId(organizationId);
        Subject subject = requireElectiveSubject(subjectId, organizationId, academicYearId);
        Integer standardId = subject.getStandard().getId();
        var classMappings = studentStandardRepository.findAllByStandard_IdAndOrganization_IdAndAcademicYear_Id(
                standardId, organizationId, academicYearId);
        Set<Integer> enrolledIds = studentSubjectRepository
                .findAllByOrganization_IdAndSubject_IdAndAcademicYear_Id(
                        organizationId, subjectId, academicYearId)
                .stream()
                .map(mapping -> mapping.getStudent().getId())
                .collect(java.util.stream.Collectors.toSet());
        List<Map<String, Object>> students = classMappings.stream()
                .map(mapping -> mapping.getStudent())
                .filter(student -> Boolean.TRUE.equals(student.getActive()))
                .map(student -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", student.getId());
                    item.put("first_name", student.getFirstName());
                    item.put("last_name", student.getLastName());
                    item.put("roll_number", student.getRollNumber());
                    item.put("enrolled", enrolledIds.contains(student.getId()));
                    return item;
                })
                .toList();
        return ApiResponseDto.success("Students loaded", Map.of("students", students));
    }

    @RequiresPermission("EDIT_SUBJECT")
    @Transactional
    public ApiResponseDto<Map<String, Object>> assignElectiveStudents(Integer subjectId,
            Map<String, Object> input) {
        Integer organizationId = currentUserService.organizationId();
        Integer academicYearId = organizationService.currentAcademicYearId(organizationId);
        Subject subject = requireElectiveSubject(subjectId, organizationId, academicYearId);
        Object rawIds = input.get("student_ids");
        if (!(rawIds instanceof List<?> requestedIds)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "student_ids must be an array");
        }
        Set<Integer> selectedIds = new HashSet<>();
        for (Object rawId : requestedIds) {
            Integer studentId = integer(rawId);
            if (studentId == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "student_ids must contain valid IDs");
            }
            selectedIds.add(studentId);
        }

        var classMappings = studentStandardRepository.findAllByStandard_IdAndOrganization_IdAndAcademicYear_Id(
                subject.getStandard().getId(), organizationId, academicYearId);
        Map<Integer, com.ellifo.backend.entity.Student> classStudents = new HashMap<>();
        classMappings.stream().map(mapping -> mapping.getStudent())
                .filter(student -> Boolean.TRUE.equals(student.getActive()))
                .forEach(student -> classStudents.put(student.getId(), student));
        if (!classStudents.keySet().containsAll(selectedIds)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Every selected student must belong to this class in the current academic year");
        }

        List<StudentSubject> existing = studentSubjectRepository
                .findAllByOrganization_IdAndSubject_IdAndAcademicYear_Id(
                        organizationId, subjectId, academicYearId);
        List<StudentSubject> removed = existing.stream()
                .filter(mapping -> !selectedIds.contains(mapping.getStudent().getId()))
                .toList();
        if (!removed.isEmpty())
            studentSubjectRepository.deleteAll(removed);

        Set<Integer> alreadyEnrolled = existing.stream()
                .filter(mapping -> selectedIds.contains(mapping.getStudent().getId()))
                .map(mapping -> mapping.getStudent().getId())
                .collect(java.util.stream.Collectors.toSet());
        var organization = subject.getOrganization();
        var academicYear = subject.getAcademicYear();
        List<StudentSubject> additions = new ArrayList<>();
        for (Integer studentId : selectedIds) {
            if (alreadyEnrolled.contains(studentId))
                continue;
            StudentSubject mapping = new StudentSubject();
            mapping.setOrganization(organization);
            mapping.setAcademicYear(academicYear);
            mapping.setSubject(subject);
            mapping.setStudent(classStudents.get(studentId));
            mapping.setCreatedAt(Instant.now());
            mapping.setUpdatedAt(Instant.now());
            additions.add(mapping);
        }
        if (!additions.isEmpty())
            studentSubjectRepository.saveAll(additions);
        return ApiResponseDto.success("Elective students updated", Map.of("assigned_count", selectedIds.size()));
    }

    private Subject requireElectiveSubject(Integer subjectId, Integer organizationId, Integer academicYearId) {
        if (academicYearId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Set up an academic year first");
        }
        Subject subject = requireInOrganization(subjectId, organizationId);
        if (!subject.isElective()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Students can only be assigned to elective subjects");
        }
        if (subject.getStandard() == null || subject.getAcademicYear() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Elective subject class was not found in the current academic year");
        }
        var standard = standardService.requireInOrganization(subject.getStandard().getId(), organizationId);
        if (standard.getAcademicYear() == null
                || !academicYearId.equals(subject.getAcademicYear().getId())
                || !academicYearId.equals(standard.getAcademicYear().getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Elective subject class was not found in the current academic year");
        }
        return subject;
    }

    private Map<String, Object> toMap(Subject subject) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", subject.getId());
        item.put("organization_id", subject.getOrganization().getId());
        item.put("standard_id", subject.getStandard() == null ? null : subject.getStandard().getId());
        item.put("academic_year_id", subject.getAcademicYear() == null ? null : subject.getAcademicYear().getId());
        item.put("name", subject.getName());
        item.put("code", subject.getCode());
        item.put("description", subject.getDescription());
        item.put("is_active", subject.isActive());
        item.put("is_elective", subject.isElective());
        item.put("created_at", subject.getCreatedAt());
        item.put("updated_at", subject.getUpdatedAt());
        return item;
    }

    private static String value(Map<String, Object> input, String key) {
        Object value = input.get(key);
        if (value == null || value.toString().isBlank())
            return null;
        return value.toString().trim();
    }

    private static Integer integer(Object value) {
        if (value instanceof Number number)
            return number.intValue();
        try {
            return value == null ? null : Integer.valueOf(value.toString());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private static boolean booleanValue(Object value, boolean defaultValue) {
        return value == null ? defaultValue : Boolean.parseBoolean(value.toString());
    }
}
