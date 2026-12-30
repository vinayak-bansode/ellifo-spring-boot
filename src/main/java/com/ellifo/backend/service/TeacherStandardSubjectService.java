package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.TeacherStandardSubjectRequestDto;
import com.ellifo.backend.dto.TeacherStandardSubjectResponseDto;
import com.ellifo.backend.dto.IdResponseDto;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import com.ellifo.backend.entity.TeacherStandardSubject;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.TeacherStandardSubjectRepository;
import com.ellifo.backend.security.RequiresPermission;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class TeacherStandardSubjectService {
    private final CurrentUserService currentUserService;
    private final TeacherStandardSubjectRepository assignmentRepository;
    private final UserService userService;
    private final StandardService standardService;
    private final SubjectService subjectService;
    private final EntityManager entityManager;

    @Transactional(readOnly = true)
    public ApiResponseDto<List<TeacherStandardSubjectResponseDto>> listForCurrentOrganization() {
        Integer organizationId = currentUserService.organizationId();
        return ApiResponseDto.success(assignmentResponses(
                assignmentsForCurrentOrganization(organizationId), true));
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<List<TeacherStandardSubjectResponseDto>> listForStandards(
            Set<Integer> standardIds) {
        if (standardIds == null || standardIds.isEmpty())
            return ApiResponseDto.success(List.of());
        Integer organizationId = currentUserService.organizationId();
        List<TeacherStandardSubject> assignments = assignmentsForCurrentOrganization(organizationId)
                .stream()
                .filter(assignment -> assignment.getStandard() != null
                        && standardIds.contains(assignment.getStandard().getId()))
                .toList();
        return ApiResponseDto.success(assignmentResponses(assignments, true));
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<List<TeacherStandardSubjectResponseDto>> listForUser() {
        Integer org = currentUserService.organizationId(), userId = currentUserService.userId();
        return ApiResponseDto.success(assignmentResponses(
                assignmentRepository.findForUser(userId, org), false));
    }

    private List<TeacherStandardSubject> assignmentsForCurrentOrganization(Integer organizationId) {
        Integer academicYearId = currentUserService.academicYearId();
        return academicYearId == null
                ? assignmentRepository.findAllByOrganization_Id(organizationId)
                : assignmentRepository.findAllByOrganization_IdAndAcademicYear_Id(
                        organizationId, academicYearId);
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<TeacherStandardSubjectResponseDto> getById(Integer id) {
        var assignment = assignmentRepository
                .findScoped(id, currentUserService.organizationId())
                .orElseThrow(
                        () -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND, "Teacher assignment not found"));
        return ApiResponseDto.success(assignmentResponse(assignment, false));
    }

    @Transactional
    public ApiResponseDto<TeacherStandardSubjectResponseDto> update(
            Integer id, TeacherStandardSubjectRequestDto body) {
        Integer org = currentUserService.organizationId();
        var assignment = assignmentRepository
                .findScoped(id, org)
                .orElseThrow(
                        () -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND, "Teacher assignment not found"));
        Integer teacherId = body.getUserId();
        if (teacherId != null)
            assignment.setUser(userService.requireInOrganization(teacherId, org));
        Integer standardId = body.getStandardId() != null
                ? body.getStandardId()
                : assignment.getStandard() == null ? null : assignment.getStandard().getId();
        Integer subjectId = body.getSubjectId() != null
                ? body.getSubjectId()
                : assignment.getSubject() == null ? null : assignment.getSubject().getId();
        assignment.setStandard(
                standardId == null ? null : standardService.reference(standardId));
        assignment.setSubject(
                subjectId == null ? null : subjectService.reference(subjectId));
        if (body.getType() != null) {
            assignment.setType(body.getType().toUpperCase(java.util.Locale.ROOT));
        }
        if (body.getClassTeacher() != null)
            assignment.setClassTeacher(body.getClassTeacher());
        assignment.setUpdatedAt(Instant.now());
        return ApiResponseDto.success(
                "Teacher assignment updated",
                assignmentResponse(assignmentRepository.save(assignment), false));
    }

    @Transactional
    public ApiResponseDto<IdResponseDto> delete(Integer id) {
        var assignment = assignmentRepository
                .findScoped(id, currentUserService.organizationId())
                .orElseThrow(
                        () -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND, "Teacher assignment not found"));
        assignmentRepository.delete(assignment);
        return ApiResponseDto.success("Teacher assignment deleted", new IdResponseDto(id));
    }

    @RequiresPermission("ADD_TEACHER_ASSIGNMENT")
    @Transactional
    public ResponseEntity<ApiResponseDto<TeacherStandardSubjectResponseDto>> create(
            TeacherStandardSubjectRequestDto request) {
        Integer organizationId = currentUserService.organizationId();
        Integer teacherId = request.getUserId();
        String type = request.getType();

        User teacher = userService.requireInOrganization(teacherId, organizationId);
        if (!teacher.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "This teacher has exited and cannot be assigned");
        }

        Integer standardId = request.getStandardId();
        Integer subjectId = request.getSubjectId();
        var standard = standardId == null ? null : standardService.reference(standardId);
        var subject = subjectId == null ? null : subjectService.reference(subjectId);
        Integer yearId = currentUserService.academicYearId();
        var academicYear = yearId == null ? null
                : entityManager.getReference(com.ellifo.backend.entity.AcademicYear.class, yearId);
        boolean classTeacher = Boolean.TRUE.equals(request.getClassTeacher());
        String normalizedType = type.toUpperCase();

        var existing = assignmentRepository.findMatchingAssignment(
                organizationId, teacherId, normalizedType, standardId, subjectId, yearId);
        if (existing.isPresent()) {
            return ResponseEntity.ok(
                    ApiResponseDto.success("Assignment already exists", assignmentResponse(existing.get(), false)));
        }

        TeacherStandardSubject assignment = new TeacherStandardSubject();
        assignment.setUser(teacher);
        assignment.setOrganization(
                entityManager.getReference(com.ellifo.backend.entity.Organization.class, organizationId));
        assignment.setType(normalizedType);
        assignment.setStandard(standard);
        assignment.setSubject(subject);
        assignment.setAcademicYear(academicYear);
        assignment.setClassTeacher(classTeacher);
        assignment.setCreatedAt(Instant.now());
        assignment.setUpdatedAt(Instant.now());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        ApiResponseDto.success(
                                "Assignment created",
                                assignmentResponse(assignmentRepository.save(assignment), false)));
    }

    private TeacherStandardSubjectResponseDto assignmentResponse(
            TeacherStandardSubject assignment, boolean includeTeacherDetails) {
        User teacher = assignment.getUser();
        var standard = assignment.getStandard();
        var subject = assignment.getSubject();
        return new TeacherStandardSubjectResponseDto(
                assignment.getId(),
                teacher.getId(),
                assignment.getOrganization().getId(),
                assignment.getType(),
                standard == null ? null : standard.getId(),
                subject == null ? null : subject.getId(),
                assignment.getAcademicYear() == null ? null : assignment.getAcademicYear().getId(),
                assignment.isClassTeacher(),
                includeTeacherDetails ? teacher.getFirstName() + " " + teacher.getLastName() : null,
                includeTeacherDetails ? teacher.getEmail() : null,
                includeTeacherDetails ? assignment.getCreatedAt() : null,
                includeTeacherDetails ? assignment.getUpdatedAt() : null,
                standard == null
                        ? null
                        : new TeacherStandardSubjectResponseDto.Standard(
                                standard.getId(),
                                standard.getClassName(),
                                standard.getSection(),
                                standard.getStream(),
                                standard.getRoomName()),
                subject == null
                        ? null
                        : new TeacherStandardSubjectResponseDto.Subject(
                                subject.getId(), subject.getName(), subject.getCode(), subject.isElective()));
    }

    /** Skips legacy assignment rows whose subject was removed outside the API. */
    private List<TeacherStandardSubjectResponseDto> assignmentResponses(
            List<TeacherStandardSubject> assignments, boolean includeTeacherDetails) {
        List<TeacherStandardSubjectResponseDto> responses = new ArrayList<>();
        for (TeacherStandardSubject assignment : assignments) {
            try {
                responses.add(assignmentResponse(assignment, includeTeacherDetails));
            } catch (EntityNotFoundException ignored) {
                // A dangling historical subject_id must not take down school pages.
            }
        }
        return responses;
    }

    private boolean sameId(Object relation, Integer id) {
        if (relation == null)
            return id == null;
        if (relation instanceof com.ellifo.backend.entity.Standard standard)
            return standard.getId().equals(id);
        if (relation instanceof com.ellifo.backend.entity.Subject subject)
            return subject.getId().equals(id);
        if (relation instanceof com.ellifo.backend.entity.AcademicYear year)
            return year.getId().equals(id);
        return false;
    }

    private Integer parseInteger(Object value) {
        if (value instanceof Number number)
            return number.intValue();
        try {
            return value == null ? null : Integer.valueOf(value.toString());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

}
