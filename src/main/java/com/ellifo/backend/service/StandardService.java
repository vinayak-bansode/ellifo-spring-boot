package com.ellifo.backend.service;

import com.ellifo.backend.entity.Standard;
import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.repository.StandardRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class StandardService {
    private final StandardRepository standardRepository;
    private final OrganizationService organizationService;

    @Transactional(readOnly = true)
    public ApiResponseDto<List<Map<String, Object>>> list(Integer organizationId, Integer academicYearId) {
        List<Map<String, Object>> data = standardRepository
                .findAllByOrganization_IdAndAcademicYear_Id(organizationId, academicYearId)
                .stream().map(this::toMap).toList();
        return ApiResponseDto.success(data);
    }

    @Transactional
    public ApiResponseDto<Map<String, Object>> create(Integer organizationId, Integer yearId, Map<String, Object> input) {
        String className = required(input, "class_name");
        if (yearId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Set up an academic year first");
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
        if (input.containsKey("class_name") && value(input, "class_name") != null) standard.setClassName(value(input, "class_name"));
        if (input.containsKey("section")) standard.setSection(value(input, "section"));
        if (input.containsKey("stream")) standard.setStream(value(input, "stream"));
        if (input.containsKey("room_name")) standard.setRoomName(value(input, "room_name"));
        standard.setUpdatedAt(Instant.now());
        return ApiResponseDto.success("Standard updated", toMap(standard));
    }

    @Transactional
    public ApiResponseDto<Map<String, Object>> delete(Integer orgId, Integer id) {
        Standard standard = standardRepository.findByIdAndOrganization_Id(id, orgId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Standard not found"));
        standardRepository.delete(standard);
        return ApiResponseDto.success("Standard deleted", Map.of());
    }

    private Map<String, Object> toMap(Standard standard) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", standard.getId()); data.put("class_name", standard.getClassName());
        data.put("section", standard.getSection()); data.put("stream", standard.getStream());
        data.put("room_name", standard.getRoomName()); data.put("organization_id", standard.getOrganization().getId());
        data.put("academic_year_id", standard.getAcademicYear() == null ? null : standard.getAcademicYear().getId());
        data.put("created_at", standard.getCreatedAt()); data.put("updated_at", standard.getUpdatedAt());
        return data;
    }

    private static String required(Map<String, Object> map, String key) {
        String value = value(map, key);
        if (value == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Class name is required");
        return value;
    }

    private static String value(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value == null || value.toString().isBlank()) return null;
        return value.toString().trim();
    }
}
