package com.ellifo.backend.service;

import org.springframework.stereotype.Service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.SyncCheckRequestDto;
import com.ellifo.backend.repository.AcademicYearRepository;
import com.ellifo.backend.repository.EntitySyncVersionRepository;
import java.util.*;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SyncService {
  private static final List<String> ENTITIES =
      List.of(
          "academic_years",
          "standards",
          "subjects",
          "teacher_assignments",
          "staff",
          "students",
          "templates",
          "timetable",
          "academic_planner",
          "academic_planner_holidays",
          "exams",
          "attendance",
          "subject_attendance");
  private final EntitySyncVersionRepository repository;
  private final CurrentUserService currentUserService;
  private final AcademicYearRepository academicYearRepository;
  public ApiResponseDto<Object> checkSynchronizationStatus(SyncCheckRequestDto request) {
    Integer org = currentUserService.organizationId();
    Map<String, Long> client = request == null || request.versions() == null ? Map.of() : request.versions();
    Map<String, Long> versions = new LinkedHashMap<>();
    ENTITIES.forEach(x -> versions.put(x, 0L));
    repository
        .findAllByOrganization_Id(org)
        .forEach(
            x -> {
              if (versions.containsKey(x.getEntityName()))
                versions.put(x.getEntityName(), x.getVersion());
            });
    Map<String, Long> changed = new LinkedHashMap<>();
    versions.forEach(
        (k, v) -> {
          if (!client.containsKey(k) || client.get(k) != v) changed.put(k, v);
        });
    Integer yearId = currentUserService.academicYearId();
    String yearName =
        yearId == null
            ? null
            : academicYearRepository
                .findByIdAndOrganization_Id(yearId, org)
                .map(y -> y.getName())
                .orElse(null);
    return ApiResponseDto.<Object>success(null)
        .withExtra("versions", versions)
        .withExtra("changed", changed)
        .withExtra("current_academic_year_id", yearId)
        .withExtra("current_academic_year_name", yearName);
  }

}
