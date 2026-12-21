package com.ellifo.backend.service;

import com.ellifo.backend.entity.Standard;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.repository.TeacherStandardSubjectRepository;
import com.ellifo.backend.repository.StandardRepository;
import com.ellifo.backend.repository.SubjectRepository;
import com.ellifo.backend.repository.StudentSubjectRepository;
import com.ellifo.backend.repository.StudentStandardRepository;
import com.ellifo.backend.security.PermissionEvaluator;
import com.ellifo.backend.security.RequiresPermission;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.core.context.SecurityContextHolder;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class StandardService {
    private final StandardRepository standardRepository;
    private final OrganizationService organizationService;
    private final CurrentUserService currentUserService;
    private final TeacherStandardSubjectRepository assignmentRepository;
    private final SubjectRepository subjectRepository;
    private final StudentSubjectRepository studentSubjectRepository;
    private final StudentStandardRepository studentStandardRepository;
    private final PermissionEvaluator permissionEvaluator;

    @RequiresPermission(value = "VIEW_STANDARD", allowScoped = true)
    @Transactional(readOnly = true)
    public ApiResponseDto<List<Map<String, Object>>> listForUser(Integer userId) {
        User user = currentUserService.requireUser(userId);
        Integer yearId = user.getOrganization().getCurrentAcademicYear() == null
                ? null
                : user.getOrganization().getCurrentAcademicYear().getId();
        String scope = permissionEvaluator.standardViewScope(SecurityContextHolder.getContext().getAuthentication());
        if ("ALL".equals(scope))
            return list(user.getOrganization().getId(), yearId);
        Set<Integer> allowedIds = assignmentRepository.findAllByOrganization_Id(user.getOrganization().getId()).stream()
                .filter(assignment -> assignment.getUser().getId().equals(userId))
                .filter(assignment -> yearId == null || (assignment.getAcademicYear() != null
                        && yearId.equals(assignment.getAcademicYear().getId())))
                .filter(assignment -> !"SUBJECT".equals(scope)
                        || "SUBJECT_TEACHER".equalsIgnoreCase(assignment.getType()))
                .map(assignment -> assignment.getStandard() == null ? null : assignment.getStandard().getId())
                .filter(id -> id != null).collect(java.util.stream.Collectors.toSet());
        return list(user.getOrganization().getId(), yearId, allowedIds);
    }

    @RequiresPermission("ADD_STANDARD")
    @Transactional
    public ApiResponseDto<Map<String, Object>> createForUser(Integer userId, Map<String, Object> input) {
        User user = currentUserService.requireUser(userId);
        Integer yearId = user.getOrganization().getCurrentAcademicYear() == null
                ? null
                : user.getOrganization().getCurrentAcademicYear().getId();
        return create(user.getOrganization().getId(), yearId, input);
    }

    public Standard requireInOrganization(Integer standardId, Integer organizationId) {
        return standardRepository.findByIdAndOrganization_Id(standardId, organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found"));
    }

    @RequiresPermission("EDIT_STANDARD")
    @Transactional
    public ApiResponseDto<Map<String, Object>> updateForUser(Integer userId, Integer standardId,
            Map<String, Object> input) {
        return update(currentUserService.organizationId(), standardId, input);
    }

    @RequiresPermission("DELETE_STANDARD")
    @Transactional
    public ApiResponseDto<Map<String, Object>> deleteForUser(Integer userId, Integer standardId) {
        return delete(currentUserService.organizationId(), standardId);
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<List<Map<String, Object>>> list(Integer organizationId, Integer academicYearId) {
        return list(organizationId, academicYearId, null);
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<List<Map<String, Object>>> list(Integer organizationId, Integer academicYearId,
            Set<Integer> allowedStandardIds) {
        List<Map<String, Object>> data = standardRepository
                .findAllByOrganization_IdAndAcademicYear_Id(organizationId, academicYearId)
                .stream()
                .filter(standard -> allowedStandardIds == null || allowedStandardIds.contains(standard.getId()))
                .map(this::toMap).toList();
        return ApiResponseDto.success(data);
    }

    @Transactional
    public ApiResponseDto<Map<String, Object>> create(Integer organizationId, Integer yearId,
            Map<String, Object> input) {
        String className = required(input, "class_name");
        if (yearId == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Set up an academic year first");
        String section = value(input, "section");
        String stream = value(input, "stream");
        if (standardRepository.existsByOrganization_IdAndAcademicYear_IdAndClassNameAndSectionAndStream(
                organizationId, yearId, className, section, stream)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Standard already exists");
        }
        Standard standard = new Standard();
        standard.setOrganization(organizationService.findActive(organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found")));
        standard.setAcademicYear(organizationService.findAcademicYear(yearId, organizationId));
        standard.setClassName(className);
        standard.setSection(section);
        standard.setStream(stream);
        standard.setRoomName(value(input, "room_name"));
        standard.setCreatedAt(Instant.now());
        standard.setUpdatedAt(Instant.now());
        return ApiResponseDto.success("Standard created", toMap(standardRepository.save(standard)));
    }

    @Transactional
    public ApiResponseDto<Map<String, Object>> update(Integer orgId, Integer id, Map<String, Object> input) {
        Standard standard = standardRepository.findByIdAndOrganization_Id(id, orgId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Standard not found"));
        if (input.containsKey("class_name") && value(input, "class_name") != null)
            standard.setClassName(value(input, "class_name"));
        if (input.containsKey("section"))
            standard.setSection(value(input, "section"));
        if (input.containsKey("stream"))
            standard.setStream(value(input, "stream"));
        if (input.containsKey("room_name"))
            standard.setRoomName(value(input, "room_name"));
        standard.setUpdatedAt(Instant.now());
        return ApiResponseDto.success("Standard updated", toMap(standard));
    }

    @Transactional
    public ApiResponseDto<Map<String, Object>> delete(Integer orgId, Integer id) {
        Standard standard = standardRepository.findByIdAndOrganization_Id(id, orgId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Standard not found"));
        List<Integer> subjectIds = subjectRepository.findAllByOrganization_IdAndStandard_Id(orgId, id).stream()
                .map(com.ellifo.backend.entity.Subject::getId)
                .toList();
        if (!subjectIds.isEmpty()) {
            studentSubjectRepository.deleteAllByOrganization_IdAndSubject_IdIn(orgId, subjectIds);
            assignmentRepository.deleteAllByOrganization_IdAndSubject_IdIn(orgId, subjectIds);
            subjectRepository.deleteAllByIdInBatch(subjectIds);
        }
        assignmentRepository.deleteAllByOrganization_IdAndStandard_Id(orgId, id);
        studentStandardRepository.deleteAllByOrganization_IdAndStandard_Id(orgId, id);
        standardRepository.delete(standard);
        return ApiResponseDto.success("Standard and its subject mappings deleted", Map.of(
                "subjects_deleted", subjectIds.size()));
    }

    private Map<String, Object> toMap(Standard standard) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", standard.getId());
        data.put("class_name", standard.getClassName());
        data.put("section", standard.getSection());
        data.put("stream", standard.getStream());
        data.put("room_name", standard.getRoomName());
        data.put("organization_id", standard.getOrganization().getId());
        data.put("academic_year_id", standard.getAcademicYear() == null ? null : standard.getAcademicYear().getId());
        data.put("created_at", standard.getCreatedAt());
        data.put("updated_at", standard.getUpdatedAt());
        return data;
    }

    private static String required(Map<String, Object> map, String key) {
        String value = value(map, key);
        if (value == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Class name is required");
        return value;
    }

    private static String value(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value == null || value.toString().isBlank())
            return null;
        return value.toString().trim();
    }
}
