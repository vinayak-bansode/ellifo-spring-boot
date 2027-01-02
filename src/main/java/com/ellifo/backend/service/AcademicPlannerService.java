package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.AcademicPlannerResponseDto;
import com.ellifo.backend.dto.PagedDataResponseDto;
import com.ellifo.backend.dto.AcademicPlannerListQueryDto;
import com.ellifo.backend.dto.AcademicPlannerRequestDto;
import com.ellifo.backend.constants.AcademicPlannerPriority;
import com.ellifo.backend.constants.AcademicPlannerStatus;
import com.ellifo.backend.constants.AcademicPlannerType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ellifo.backend.entity.*;
import static com.ellifo.backend.exception.ApiErrors.badRequest;
import static com.ellifo.backend.exception.ApiErrors.notFound;
import com.ellifo.backend.repository.AcademicPlannerRepository;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.beans.factory.annotation.Value;

@Service
@RequiredArgsConstructor
public class AcademicPlannerService {
  @Value("${app.academic-planner-upload-dir:uploads/planner}")
  private String uploadDirectory;
  private final AcademicPlannerRepository repository;
  private final CurrentUserService currentUserService;
  private final AccessibleDataService accessibleDataService;
  private final EntityManager entityManager;
  private final ObjectMapper objectMapper;
  private final NotificationEventPublisher notificationEvents;

  @Transactional(readOnly = true)
  public ApiResponseDto<PagedDataResponseDto<AcademicPlannerResponseDto>> list(
      AcademicPlannerListQueryDto query) {
    List<Integer> allowed = viewerStandards(
        currentUserService.organizationId(), query.getAcademicYearId(), null);
    Instant from = query.getStartDate() == null ? null : query.getStartDate().atStartOfDay(ZoneOffset.UTC).toInstant();
    Instant to = query.getEndDate() == null ? null
        : query.getEndDate().plusDays(1).atStartOfDay(ZoneOffset.UTC).minusNanos(1).toInstant();
    Integer organizationId = currentUserService.organizationId();
    if (allowed == null) {
      var page = repository.findFilteredPage(
          organizationId, query.getAcademicYearId(), query.getTypeFilter(),
          query.getStatusFilter(), query.getPriorityFilter(), query.getSearch(), from, to,
          org.springframework.data.domain.PageRequest.of(query.getPage() - 1, query.getLimit()));
      return ApiResponseDto.success(new PagedDataResponseDto<>(
          page.getTotalElements(), query.getPage(), query.getLimit(), page.getTotalPages(),
          page.getContent().stream().map(this::toAcademicPlannerResponse).toList()));
    }
    List<AcademicPlannerResponseDto> rows = repository.findFiltered(
        organizationId, query.getAcademicYearId(), query.getTypeFilter(),
        query.getStatusFilter(), query.getPriorityFilter(), query.getSearch(), from, to).stream()
        .filter(p -> visible(p, allowed))
        .map(this::toAcademicPlannerResponse)
        .toList();
    int page = query.getPage(),
        limit = query.getLimit(),
        start = Math.min(rows.size(), (page - 1) * limit);
    PagedDataResponseDto<AcademicPlannerResponseDto> data =
        new PagedDataResponseDto<>(
            rows.size(),
            page,
            limit,
            (int) Math.ceil((double) rows.size() / limit),
            rows.subList(start, Math.min(rows.size(), start + limit)));
    return ApiResponseDto.success(data);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> get(Integer id) {
    List<Integer> allowed = viewerStandards(
        currentUserService.organizationId(), currentUserService.academicYearId(), null);
    AcademicPlanner p = repository
        .findScoped(currentUserService.organizationId(), id)
        .filter(x -> visible(x, allowed))
        .orElseThrow(() -> notFound("Planner entry not found"));
    return ApiResponseDto.success(toAcademicPlannerResponse(p));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> byEmail(String email) {
    throw notFound("Planner entry not found");
  }

  @Transactional
  public ApiResponseDto<?> create(AcademicPlannerRequestDto body) {
    AcademicPlanner p = new AcademicPlanner();
    p.setOrganization(entityManager.getReference(Organization.class, currentUserService.organizationId()));
    p.setAcademicYear(currentUserService.academicYearId() == null ? null
        : entityManager.getReference(AcademicYear.class, currentUserService.academicYearId()));
    p.setCreator(entityManager.getReference(User.class, currentUserService.userId()));
    applyPlannerRequest(p, body, false);
    p.setCreatedAt(Instant.now());
    p.setUpdatedAt(Instant.now());
    AcademicPlanner saved = repository.save(p);
    publishPlanner(saved);
    return ApiResponseDto.success("Planner entry created successfully", toAcademicPlannerResponse(saved));
  }

  @Transactional
  public ApiResponseDto<?> update(Integer id, AcademicPlannerRequestDto body) {
    AcademicPlanner p = repository.findScoped(currentUserService.organizationId(), id)
        .orElseThrow(() -> notFound("Planner entry not found"));
    AcademicPlannerStatus before = p.getStatus();
    applyPlannerRequest(p, body, true);
    p.setUpdatedAt(Instant.now());
    AcademicPlanner saved = repository.save(p);
    if (before != AcademicPlannerStatus.Published
        && saved.getStatus() == AcademicPlannerStatus.Published)
      publishPlanner(saved);
    return ApiResponseDto.success("Planner entry updated successfully", toAcademicPlannerResponse(saved));
  }

  @Transactional
  public ApiResponseDto<?> changeStatus(Integer id, AcademicPlannerStatus status) {
    AcademicPlanner p = repository
        .findScoped(currentUserService.organizationId(), id)
        .orElseThrow(() -> notFound("Planner entry not found"));
    AcademicPlannerStatus before = p.getStatus();
    p.setStatus(status);
    p.setUpdatedAt(Instant.now());
    AcademicPlanner saved = repository.save(p);
    if (before != AcademicPlannerStatus.Published && status == AcademicPlannerStatus.Published)
      publishPlanner(saved);
    return ApiResponseDto.success("Status updated successfully", toAcademicPlannerResponse(saved));
  }

  @Transactional
  public ApiResponseDto<Void> delete(List<Integer> ids) {
    long deleted = repository.deleteAllByOrganization_IdAndIdIn(
        currentUserService.organizationId(), ids);
    if (deleted == 0)
      throw notFound("No planner entries found to delete");
    return ApiResponseDto.<Void>success("Planner entries deleted successfully", null)
        .withExtra("deletedCount", deleted);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<AcademicPlannerResponseDto>> upcoming(int days, Integer year) {
    LocalDateTime now = LocalDateTime.now(), end = now.plusDays(days);
    List<Integer> allowed = viewerStandards(currentUserService.organizationId(), year, null);
    List<AcademicPlannerResponseDto> rows = repository.findUpcomingEvents(
        currentUserService.organizationId(), year, now.toInstant(ZoneOffset.UTC), end.toInstant(ZoneOffset.UTC))
        .stream()
        .filter(p -> visible(p, allowed))
        .map(this::toAcademicPlannerResponse)
        .toList();
    return ApiResponseDto.success(rows);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<AcademicPlannerResponseDto>> holidays(
      int year, int month, Integer academicYearId) {
    Integer org = currentUserService.organizationId();
    LocalDate first = LocalDate.of(year, month, 1),
        last = first.withDayOfMonth(first.lengthOfMonth());
    List<Integer> allowed = viewerStandards(org, academicYearId, null);
    List<AcademicPlannerResponseDto> rows = repository.findPublishedIntersecting(
        org, academicYearId, AcademicPlannerType.Holiday, first.atStartOfDay(ZoneOffset.UTC).toInstant(),
        last.plusDays(1).atStartOfDay(ZoneOffset.UTC).minusNanos(1).toInstant()).stream()
        .filter(p -> visible(p, allowed))
        .map(this::toAcademicPlannerResponse)
        .toList();
    return ApiResponseDto.success(rows);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<Map<String, List<AcademicPlannerResponseDto>>> calendar(
      int year, int month, Integer academicYearId) {
    Integer org = currentUserService.organizationId();
    LocalDate first = LocalDate.of(year, month, 1),
        last = first.withDayOfMonth(first.lengthOfMonth());
    List<Integer> allowed = viewerStandards(org, academicYearId, null);
    Map<String, List<AcademicPlannerResponseDto>> result = new LinkedHashMap<>();
    for (AcademicPlanner p : repository.findPublishedIntersecting(
        org, academicYearId, null, first.atStartOfDay(ZoneOffset.UTC).toInstant(),
        last.plusDays(1).atStartOfDay(ZoneOffset.UTC).minusNanos(1).toInstant())) {
      if (p.getStatus() != AcademicPlannerStatus.Published
          || p.getStartDate() == null
          || p.getStartDate().atZone(ZoneOffset.UTC).toLocalDate().isAfter(last)
          || Optional.ofNullable(p.getEndDate())
              .orElse(p.getStartDate())
              .atZone(ZoneOffset.UTC)
              .toLocalDate()
              .isBefore(first)
          || (academicYearId != null
              && (p.getAcademicYear() == null
                  || !p.getAcademicYear().getId().equals(academicYearId)))
          || !visible(p, allowed))
        continue;
      String key = p.getStartDate().toString().substring(0, 10);
      List<AcademicPlannerResponseDto> day =
          result.computeIfAbsent(key, ignored -> new ArrayList<>());
      day.add(toAcademicPlannerResponse(p));
    }
    return ApiResponseDto.success(result);
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> upload(List<MultipartFile> files) {
    Integer org = currentUserService.organizationId();
    Path root = Path.of(uploadDirectory, String.valueOf(org)).toAbsolutePath().normalize();
    List<Map<String, Object>> data = new ArrayList<>();
    for (MultipartFile file : files) {
      if (file.isEmpty())
        continue;
      if (file.getSize() > 20L * 1024 * 1024)
        throw new ResponseStatusException(
            HttpStatus.PAYLOAD_TOO_LARGE, "Each attachment must be 20 MB or smaller");
      String original = Objects.toString(file.getOriginalFilename(), "attachment")
          .replaceAll("[^A-Za-z0-9._-]", "_");
      String name = UUID.randomUUID() + "-" + original;
      try {
        Files.createDirectories(root);
        file.transferTo(root.resolve(name));
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("filename", name);
        item.put("original_name", original);
        item.put("url", "/uploads/planner/" + org + "/" + name);
        item.put("size", file.getSize());
        item.put("mimetype", file.getContentType());
        data.add(item);
      } catch (Exception e) {
        throw new ResponseStatusException(
            HttpStatus.INTERNAL_SERVER_ERROR, "Could not save attachment", e);
      }
    }
    return data;
  }

  private boolean visible(AcademicPlanner p, List<Integer> allowed) {
    if (allowed == null)
      return true;
    List<Integer> targets = p.getTargetAudience();
    return targets == null || targets.isEmpty() || targets.stream().anyMatch(allowed::contains);
  }

  private void publishPlanner(AcademicPlanner p) {
    if (p.getStatus() != AcademicPlannerStatus.Published)
      return;
    notificationEvents.publish(NotificationEvent.of(
        p.getType().name().toLowerCase(Locale.ROOT),
        currentUserService.organizationId(),
        currentUserService.userId(),
        p.getId(),
        p.getTitle(),
        java.util.Objects.toString(p.getBody(), p.getTitle()),
        "ALL_ACCESSIBLE",
        List.of(),
        List.of(),
        p.getTargetAudience(),
        p.getAcademicYear() == null ? null : p.getAcademicYear().getId()));
  }

  private List<Integer> viewerStandards(Integer org, Integer year, Integer requestedStudent) {
    return accessibleDataService.standardIds(org, year, requestedStudent);
  }

  private AcademicPlannerResponseDto toAcademicPlannerResponse(AcademicPlanner p) {
    return new AcademicPlannerResponseDto(p.getId(), p.getOrganization().getId(),
        p.getAcademicYear() == null ? null : p.getAcademicYear().getId(),
        p.getCreator() == null ? null : p.getCreator().getId(), p.getType().name(), p.getTitle(), p.getBody(),
        p.getStartDate(), p.getEndDate(), p.getLocation(), p.getPriority().name(), p.getStatus().name(),
        p.getAttachments() == null ? List.of() : p.getAttachments(), p.isRecurring(),
        p.getRecurrenceRule(), p.getTargetAudience() == null ? List.of() : p.getTargetAudience(),
        p.getColorCode(), p.getCreatedAt(), p.getUpdatedAt(),
        p.getCreator() == null ? null : p.getCreator().getFirstName() + " " + p.getCreator().getLastName(),
        p.getCreator() == null ? null : p.getCreator().getAvatarUrl());
  }

  private void applyPlannerRequest(AcademicPlanner p, AcademicPlannerRequestDto b, boolean partial) {
    if (!partial || b.getType() != null) {
      p.setType(b.getType());
    }
    if (!partial || b.getTitle() != null) {
      p.setTitle(b.getTitle());
    }
    if (!partial || b.getBody() != null)
      p.setBody(b.getBody());
    if (!partial || b.getStartDate() != null)
      p.setStartDate(instant(b.getStartDate()));
    if (!partial || b.getEndDate() != null)
      p.setEndDate(instant(b.getEndDate()));
    if (!partial || b.getLocation() != null)
      p.setLocation(b.getLocation());
    if (b.getPriority() != null)
      p.setPriority(b.getPriority());
    if (b.getStatus() != null)
      p.setStatus(b.getStatus());
    if (b.getAttachments() != null && b.getAttachments().isArray())
      p.setAttachments(
          objectMapper.convertValue(b.getAttachments(), new com.fasterxml.jackson.core.type.TypeReference<>() {
          }));
    if (b.getRecurring() != null)
      p.setRecurring(b.getRecurring());
    if (b.getRecurrenceRule() != null && b.getRecurrenceRule().isObject())
      p.setRecurrenceRule(
          objectMapper.convertValue(b.getRecurrenceRule(), new com.fasterxml.jackson.core.type.TypeReference<>() {
          }));
    if (b.getTargetAudience() != null)
      p.setTargetAudience(b.getTargetAudience());
    if (b.getColorCode() != null)
      p.setColorCode(b.getColorCode());
  }

  private Instant instant(Object x) {
    if (x == null)
      return null;
    try {
      return Instant.parse(String.valueOf(x));
    } catch (Exception e) {
      try {
        return LocalDate.parse(String.valueOf(x).substring(0, 10))
            .atTime(12, 0)
            .toInstant(ZoneOffset.UTC);
      } catch (Exception ex) {
        throw badRequest("Invalid date");
      }
    }
  }

}
