package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.repository.AcademicYearRepository;
import com.ellifo.backend.repository.EntitySyncVersionRepository;
import com.ellifo.backend.service.CurrentUserService;
import com.ellifo.backend.service.OrganizationService;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/sync")
@RequiredArgsConstructor
public class SyncController {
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
  private final OrganizationService organizationService;
  private final AcademicYearRepository academicYearRepository;

  @PostMapping("/check")
  public ApiResponseDto<Object> check(@RequestBody(required = false) Map<String, Object> body) {
    Integer org = currentUserService.organizationId();
    Map<String, Object> client =
        body != null && body.get("versions") instanceof Map<?, ?> raw ? cast(raw) : Map.of();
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
          if (!client.containsKey(k) || number(client.get(k)) != v) changed.put(k, v);
        });
    Integer yearId = organizationService.currentAcademicYearId(org);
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

  @SuppressWarnings("unchecked")
  private Map<String, Object> cast(Map<?, ?> x) {
    Map<String, Object> m = new LinkedHashMap<>();
    x.forEach((k, v) -> m.put(String.valueOf(k), v));
    return m;
  }

  private long number(Object x) {
    try {
      return Long.parseLong(String.valueOf(x));
    } catch (Exception e) {
      return Long.MIN_VALUE;
    }
  }
}
