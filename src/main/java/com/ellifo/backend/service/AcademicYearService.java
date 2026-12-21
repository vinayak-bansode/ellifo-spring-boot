package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.repository.AcademicYearRepository;
import com.ellifo.backend.entity.AcademicYear;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Optional;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AcademicYearService {
    private final AcademicYearRepository academicYearRepository;

    public Optional<AcademicYear> findInOrganization(Integer academicYearId, Integer organizationId) {
        return academicYearRepository.findByIdAndOrganization_Id(academicYearId, organizationId);
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<?> listByOrganization(Integer organizationId) {
        var data = academicYearRepository.findAllByOrganization_Id(organizationId).stream().map(year -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", year.getId());
            item.put("organization_id", organizationId);
            item.put("name", year.getName());
            item.put("start_date", year.getStartDate());
            item.put("end_date", year.getEndDate());
            item.put("is_current", year.isCurrent());
            item.put("status", year.getStatus().name());
            item.put("is_active", year.isActive());
            item.put("created_by", year.getCreatedBy() == null ? null : year.getCreatedBy().getId());
            item.put("extra_data", year.getExtraData());
            item.put("createdAt", year.getCreatedAt());
            item.put("updatedAt", year.getUpdatedAt());
            return item;
        }).toList();
        return ApiResponseDto.success(data);
    }
}
