package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.TeacherStandardSubject;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.AcademicYearRepository;
import com.ellifo.backend.repository.StandardRepository;
import com.ellifo.backend.repository.SubjectRepository;
import com.ellifo.backend.repository.TeacherStandardSubjectRepository;
import com.ellifo.backend.repository.UserRepository;
import com.ellifo.backend.service.OrganizationDataService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
public class TeacherStandardSubjectController extends OrganizationScopedController {
    private final UserRepository users;
    private final OrganizationDataService dataService;
    private final TeacherStandardSubjectRepository assignmentRepository;
    private final StandardRepository standardRepository;
    private final SubjectRepository subjectRepository;
    private final AcademicYearRepository academicYearRepository;

    public TeacherStandardSubjectController(UserRepository users,
                                            OrganizationDataService dataService,
                                            TeacherStandardSubjectRepository assignmentRepository,
                                            StandardRepository standardRepository,
                                            SubjectRepository subjectRepository,
                                            AcademicYearRepository academicYearRepository) {
        super(users);
        this.users = users;
        this.dataService = dataService;
        this.assignmentRepository = assignmentRepository;
        this.standardRepository = standardRepository;
        this.subjectRepository = subjectRepository;
        this.academicYearRepository = academicYearRepository;
    }

    @GetMapping("/teacher-standard-subjects")
    public ApiResponseDto<?> list(Authentication authentication) {
        return ApiResponseDto.success(dataService.teacherAssignments(organizationId(authentication)));
    }

    @PostMapping("/teacher-standard-subjects")
    @Transactional
    public ResponseEntity<ApiResponseDto<Map<String, Object>>> create(Authentication authentication,
                                                                       @RequestBody Map<String, Object> request) {
        User actor = currentUser(authentication);
        Integer organizationId = organizationId(authentication);
        Integer teacherId = integer(request.get("user_id"));
        String type = text(request.get("type"));
        if (teacherId == null || type == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "user_id and type are required");
        }

        User teacher = userRepository().findById(teacherId)
                .filter(candidate -> candidate.getOrganization() != null
                        && candidate.getOrganization().getId().equals(organizationId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Teacher not found"));
        if (!teacher.isActive()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This teacher has exited and cannot be assigned");
        }

        Integer standardId = integer(request.get("standard_id"));
        Integer subjectId = integer(request.get("subject_id"));
        var standard = standardId == null ? null : standardRepository.findByIdAndOrganization_Id(standardId, organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found"));
        var subject = subjectId == null ? null : subjectRepository.findById(subjectId)
                .filter(item -> item.getOrganization().getId().equals(organizationId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subject not found"));
        Integer academicYearId = actor.getOrganization().getCurrentAcademicYear() == null
                ? null : actor.getOrganization().getCurrentAcademicYear().getId();
        var academicYear = academicYearId == null ? null
                : academicYearRepository.findByIdAndOrganization_Id(academicYearId, organizationId).orElse(null);

        boolean classTeacher = Boolean.parseBoolean(String.valueOf(request.getOrDefault("class_teacher", false)));
        String normalizedType = type.toUpperCase();
        var existing = assignmentRepository.findAllByOrganization_Id(organizationId).stream()
                .filter(item -> item.getUser().getId().equals(teacherId)
                        && item.getType().equalsIgnoreCase(normalizedType)
                        && sameId(item.getStandard(), standardId)
                        && sameId(item.getSubject(), subjectId)
                        && sameId(item.getAcademicYear(), academicYearId))
                .findFirst();
        if (existing.isPresent()) {
            return ResponseEntity.ok(ApiResponseDto.success("Assignment already exists", assignmentMap(existing.get())));
        }

        TeacherStandardSubject assignment = new TeacherStandardSubject();
        assignment.setUser(teacher);
        assignment.setOrganization(actor.getOrganization());
        assignment.setType(normalizedType);
        assignment.setStandard(standard);
        assignment.setSubject(subject);
        assignment.setAcademicYear(academicYear);
        assignment.setClassTeacher(classTeacher);
        assignment.setCreatedAt(Instant.now());
        assignment.setUpdatedAt(Instant.now());
        assignment = assignmentRepository.save(assignment);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseDto.success("Assignment created", assignmentMap(assignment)));
    }

    private User currentUser(Authentication authentication) {
        return userRepository().findById(Integer.valueOf(authentication.getName())).orElseThrow();
    }

    private UserRepository userRepository() {
        return users;
    }

    private Map<String, Object> assignmentMap(TeacherStandardSubject assignment) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", assignment.getId());
        data.put("user_id", assignment.getUser().getId());
        data.put("organization_id", assignment.getOrganization().getId());
        data.put("type", assignment.getType());
        data.put("standard_id", assignment.getStandard() == null ? null : assignment.getStandard().getId());
        data.put("subject_id", assignment.getSubject() == null ? null : assignment.getSubject().getId());
        data.put("academic_year_id", assignment.getAcademicYear() == null ? null : assignment.getAcademicYear().getId());
        data.put("class_teacher", assignment.isClassTeacher());
        return data;
    }

    private boolean sameId(Object relation, Integer id) {
        if (relation == null) return id == null;
        if (relation instanceof com.ellifo.backend.entity.Standard standard) return standard.getId().equals(id);
        if (relation instanceof com.ellifo.backend.entity.Subject subject) return subject.getId().equals(id);
        if (relation instanceof com.ellifo.backend.entity.AcademicYear year) return year.getId().equals(id);
        return false;
    }

    private Integer integer(Object value) {
        if (value instanceof Number number) return number.intValue();
        try {
            return value == null ? null : Integer.valueOf(value.toString());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private String text(Object value) {
        if (value == null || value.toString().isBlank()) return null;
        return value.toString().trim();
    }
}
