package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.AcademicPlanner;
import com.ellifo.backend.repository.AcademicPlannerRepository;
import com.ellifo.backend.repository.AcademicYearRepository;
import com.ellifo.backend.repository.StudentRepository;
import com.ellifo.backend.repository.StudentStandardRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import java.nio.file.*;
import java.time.*;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AcademicPlannerService {
    private final AcademicPlannerRepository repository;
    private final CurrentUserService currentUserService;
    private final OrganizationService organizationService;
    private final AcademicYearRepository academicYearRepository;
    private final StudentRepository studentRepository;
    private final StudentStandardRepository studentStandardRepository;

    @Transactional(readOnly = true)
    public ApiResponseDto<Map<String, Object>> list(Map<String, String> q) {
        Integer org = currentUserService.organizationId();
        Integer year = integer(q.get("academic_year_id"));
        if (year == null)
            year = organizationService.currentAcademicYearId(org);
        final Integer selectedYear = year;
        List<Integer> allowed = viewerStandards(org, selectedYear, null);
        List<Map<String, Object>> rows = repository.findScoped(org).stream()
                .filter(p -> selectedYear == null || p.getAcademicYear() == null
                        || p.getAcademicYear().getId().equals(selectedYear))
                .filter(p -> matches(p, q, allowed)).map(this::map).toList();
        int page = positive(q.get("page"), 1), limit = Math.min(500, positive(q.get("limit"), 20)),
                start = Math.min(rows.size(), (page - 1) * limit);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total", rows.size());
        data.put("page", page);
        data.put("limit", limit);
        data.put("totalPages", (int) Math.ceil((double) rows.size() / limit));
        data.put("data", rows.subList(start, Math.min(rows.size(), start + limit)));
        return ApiResponseDto.success(data);
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<Map<String, Object>> get(Integer id) {
        Integer org = currentUserService.organizationId();
        Integer year = organizationService.currentAcademicYearId(org);
        List<Integer> allowed = viewerStandards(org, year, null);
        AcademicPlanner p = repository.findScoped(org, id).filter(x -> visible(x, allowed))
                .orElseThrow(() -> notFound("Planner entry not found"));
        return ApiResponseDto.success(map(p));
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<Map<String, Object>> byEmail(String email) {
        throw notFound("Planner entry not found");
    }

    @Transactional
    public ApiResponseDto<Map<String, Object>> create(Map<String, Object> body) {
        Integer org = currentUserService.organizationId();
        AcademicPlanner p = new AcademicPlanner();
        p.setOrganization(currentUserService.requireUser(currentUserService.userId()).getOrganization());
        Integer year = organizationService.currentAcademicYearId(org);
        p.setAcademicYear(
                year == null ? null : academicYearRepository.findByIdAndOrganization_Id(year, org).orElse(null));
        p.setCreator(currentUserService.requireUser(currentUserService.userId()));
        apply(p, body, false);
        p.setCreatedAt(Instant.now());
        p.setUpdatedAt(Instant.now());
        return ApiResponseDto.success("Planner entry created successfully", map(repository.save(p)));
    }

    @Transactional
    public ApiResponseDto<Map<String, Object>> update(Integer id, Map<String, Object> body) {
        Integer org = currentUserService.organizationId();
        AcademicPlanner p = repository.findScoped(org, id).orElseThrow(() -> notFound("Planner entry not found"));
        apply(p, body, true);
        p.setUpdatedAt(Instant.now());
        return ApiResponseDto.success("Planner entry updated successfully", map(repository.save(p)));
    }

    @Transactional
    public ApiResponseDto<Map<String, Object>> changeStatus(Integer id, String status) {
        if (status == null || status.isBlank())
            throw bad("Status is required");
        AcademicPlanner p = repository.findScoped(currentUserService.organizationId(), id)
                .orElseThrow(() -> notFound("Planner entry not found"));
        p.setStatus(enumValue(status, List.of("Draft", "Published", "Archived", "Cancelled"), "status"));
        p.setUpdatedAt(Instant.now());
        return ApiResponseDto.success("Status updated successfully", map(repository.save(p)));
    }

    @Transactional
    public ApiResponseDto<Void> delete(List<Integer> ids) {
        if (ids == null || ids.isEmpty())
            throw bad("Please provide ids to delete");
        Integer org = currentUserService.organizationId();
        long deleted = repository.deleteAllByOrganization_IdAndIdIn(org, ids);
        if (deleted == 0)
            throw notFound("No planner entries found to delete");
        return ApiResponseDto.<Void>success("Planner entries deleted successfully", null).withExtra("deletedCount",
                deleted);
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<List<Map<String, Object>>> upcoming(int days, Integer year) {
        Integer org = currentUserService.organizationId();
        LocalDateTime now = LocalDateTime.now(), end = now.plusDays(days);
        List<Integer> allowed = viewerStandards(org, year, null);
        List<Map<String, Object>> rows = repository.findScoped(org).stream()
                .filter(p -> p.getType().equals("Event") && p.getStatus().equals("Published")
                        && p.getStartDate() != null && !p.getStartDate().isBefore(now.toInstant(ZoneOffset.UTC))
                        && !p.getStartDate().isAfter(end.toInstant(ZoneOffset.UTC)))
                .filter(p -> year == null || p.getAcademicYear() != null && p.getAcademicYear().getId().equals(year))
                .filter(p -> visible(p, allowed)).map(this::map).toList();
        return ApiResponseDto.success(rows);
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<List<Map<String, Object>>> holidays(int year, int month, Integer academicYearId) {
        Integer org = currentUserService.organizationId();
        LocalDate first = LocalDate.of(year, month, 1), last = first.withDayOfMonth(first.lengthOfMonth());
        List<Integer> allowed = viewerStandards(org, academicYearId, null);
        List<Map<String, Object>> rows = repository.findScoped(org).stream()
                .filter(p -> p.getType().equals("Holiday") && p.getStatus().equals("Published")
                        && p.getStartDate() != null
                        && !p.getStartDate().atZone(ZoneOffset.UTC).toLocalDate().isAfter(last)
                        && !Optional.ofNullable(p.getEndDate()).orElse(p.getStartDate()).atZone(ZoneOffset.UTC)
                                .toLocalDate().isBefore(first))
                .filter(p -> academicYearId == null
                        || p.getAcademicYear() != null && p.getAcademicYear().getId().equals(academicYearId))
                .filter(p -> visible(p, allowed)).map(this::map).toList();
        return ApiResponseDto.success(rows);
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<Map<String, Object>> calendar(int year, int month, Integer academicYearId) {
        Integer org = currentUserService.organizationId();
        LocalDate first = LocalDate.of(year, month, 1), last = first.withDayOfMonth(first.lengthOfMonth());
        List<Integer> allowed = viewerStandards(org, academicYearId, null);
        Map<String, Object> result = new LinkedHashMap<>();
        for (AcademicPlanner p : repository.findScoped(org)) {
            if (!p.getStatus().equals("Published") || p.getStartDate() == null
                    || p.getStartDate().atZone(ZoneOffset.UTC).toLocalDate().isAfter(last)
                    || Optional.ofNullable(p.getEndDate()).orElse(p.getStartDate()).atZone(ZoneOffset.UTC).toLocalDate()
                            .isBefore(first)
                    || (academicYearId != null
                            && (p.getAcademicYear() == null || !p.getAcademicYear().getId().equals(academicYearId)))
                    || !visible(p, allowed))
                continue;
            String key = p.getStartDate().toString().substring(0, 10);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> day = (List<Map<String, Object>>) result.computeIfAbsent(key,
                    k -> new ArrayList<>());
            day.add(map(p));
        }
        return ApiResponseDto.success(result);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> upload(List<MultipartFile> files) {
        if (files == null || files.size() > 10)
            throw bad("Upload up to 10 files at once");
        Integer org = currentUserService.organizationId();
        Path root = Path.of("uploads", "planner", String.valueOf(org)).toAbsolutePath().normalize();
        List<Map<String, Object>> data = new ArrayList<>();
        for (MultipartFile file : files) {
            if (file.isEmpty())
                continue;
            if (file.getSize() > 20L * 1024 * 1024)
                throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
                        "Each attachment must be 20 MB or smaller");
            String original = Objects.toString(file.getOriginalFilename(), "attachment").replaceAll("[^A-Za-z0-9._-]",
                    "_");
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
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not save attachment");
            }
        }
        return data;
    }

    private boolean matches(AcademicPlanner p, Map<String, String> q, List<Integer> allowed) {
        String type = q.get("type"), status = q.get("status"), priority = q.get("priority"), search = q.get("search");
        if (type != null && !type.equalsIgnoreCase("All") && !p.getType().equalsIgnoreCase(type)
                || status != null && !p.getStatus().equalsIgnoreCase(status)
                || priority != null && !Objects.equals(p.getPriority(), priority))
            return false;
        if (search != null && !search.isBlank()
                && !((p.getTitle() != null && p.getTitle().toLowerCase().contains(search.toLowerCase()))
                        || (p.getBody() != null && p.getBody().toLowerCase().contains(search.toLowerCase()))))
            return false;
        LocalDate s = date(q.get("start_date")), e = date(q.get("end_date"));
        if (s != null && p.getStartDate() != null && p.getStartDate().atZone(ZoneOffset.UTC).toLocalDate().isBefore(s))
            return false;
        if (e != null && p.getStartDate() != null && p.getStartDate().atZone(ZoneOffset.UTC).toLocalDate().isAfter(e))
            return false;
        return visible(p, allowed);
    }

    private boolean visible(AcademicPlanner p, List<Integer> allowed) {
        if (allowed == null)
            return true;
        List<Integer> targets = p.getTargetAudience();
        return targets == null || targets.isEmpty() || targets.stream().anyMatch(allowed::contains);
    }

    private List<Integer> viewerStandards(Integer org, Integer year, Integer requestedStudent) {
        String role = currentUserService.role();
        if (!"STUDENT".equals(role) && !"PARENT".equals(role))
            return null;
        var user = currentUserService.requireUser(currentUserService.userId());
        List<Integer> childIds;
        if ("STUDENT".equals(role))
            childIds = studentRepository.findFirstByOrganization_IdAndEmailIgnoreCase(org, user.getEmail())
                    .map(s -> List.of(s.getId())).orElse(List.of());
        else
            childIds = studentRepository.findAllByOrganization_Id(org).stream()
                    .filter(s -> same(s.getParentEmail(), user.getEmail()) || same(s.getParentPhone(), user.getPhone()))
                    .map(s -> s.getId()).toList();
        if (requestedStudent != null)
            childIds = childIds.stream().filter(requestedStudent::equals).toList();
        if (year == null || childIds.isEmpty())
            return List.of();
        return childIds.stream()
                .map(id -> studentStandardRepository.findByStudent_IdAndOrganization_IdAndAcademicYear_Id(id, org, year)
                        .map(x -> x.getStandard().getId()).orElse(null))
                .filter(Objects::nonNull).distinct().toList();
    }

    private Map<String, Object> map(AcademicPlanner p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("organization_id", p.getOrganization().getId());
        m.put("academic_year_id", p.getAcademicYear() == null ? null : p.getAcademicYear().getId());
        m.put("created_by", p.getCreator() == null ? null : p.getCreator().getId());
        m.put("type", p.getType());
        m.put("title", p.getTitle());
        m.put("body", p.getBody());
        m.put("start_date", p.getStartDate());
        m.put("end_date", p.getEndDate());
        m.put("location", p.getLocation());
        m.put("priority", p.getPriority());
        m.put("status", p.getStatus());
        m.put("attachments", p.getAttachments() == null ? List.of() : p.getAttachments());
        m.put("is_recurring", p.isRecurring());
        m.put("recurrence_rule", p.getRecurrenceRule());
        m.put("target_audience", p.getTargetAudience() == null ? List.of() : p.getTargetAudience());
        m.put("color_code", p.getColorCode());
        m.put("created_at", p.getCreatedAt());
        m.put("updated_at", p.getUpdatedAt());
        if (p.getCreator() != null) {
            m.put("creator_name", p.getCreator().getFirstName() + " " + p.getCreator().getLastName());
            m.put("creator_avatar", p.getCreator().getAvatarUrl());
        }
        return m;
    }

    private void apply(AcademicPlanner p, Map<String, Object> b, boolean partial) {
        if (!partial || b.containsKey("type"))
            p.setType(enumValue(text(b.get("type")), List.of("Event", "Announcement", "Holiday", "Other"), "type"));
        if (!partial || b.containsKey("title")) {
            String t = text(b.get("title"));
            if (t == null)
                throw bad("title is required");
            p.setTitle(t);
        }
        if (!partial || b.containsKey("body"))
            p.setBody(text(b.get("body")));
        if (!partial || b.containsKey("start_date"))
            p.setStartDate(instant(b.get("start_date")));
        if (!partial || b.containsKey("end_date"))
            p.setEndDate(instant(b.get("end_date")));
        if (!partial || b.containsKey("location"))
            p.setLocation(text(b.get("location")));
        if (b.containsKey("priority"))
            p.setPriority(enumValue(text(b.get("priority")), List.of("Low", "Medium", "High", "Urgent"), "priority"));
        if (b.containsKey("status"))
            p.setStatus(
                    enumValue(text(b.get("status")), List.of("Draft", "Published", "Archived", "Cancelled"), "status"));
        if (b.get("attachments") instanceof List<?> xs)
            p.setAttachments(xs.stream().filter(Map.class::isInstance).map(x -> (Map<String, Object>) x).toList());
        if (b.containsKey("is_recurring"))
            p.setRecurring(Boolean.parseBoolean(String.valueOf(b.get("is_recurring"))));
        if (b.get("recurrence_rule") instanceof Map<?, ?> map)
            p.setRecurrenceRule((Map<String, Object>) map);
        if (b.get("target_audience") instanceof List<?> xs)
            p.setTargetAudience(xs.stream().map(this::integer).filter(Objects::nonNull).toList());
        if (b.containsKey("color_code"))
            p.setColorCode(text(b.get("color_code")));
    }

    private String enumValue(String x, List<String> values, String field) {
        if (x == null)
            throw bad(field + " is required");
        return values.stream().filter(v -> v.equalsIgnoreCase(x)).findFirst()
                .orElseThrow(() -> bad("Invalid " + field));
    }

    private Instant instant(Object x) {
        if (x == null || String.valueOf(x).isBlank())
            return null;
        try {
            return Instant.parse(String.valueOf(x));
        } catch (Exception e) {
            try {
                return LocalDate.parse(String.valueOf(x).substring(0, 10)).atTime(12, 0).toInstant(ZoneOffset.UTC);
            } catch (Exception ex) {
                throw bad("Invalid date");
            }
        }
    }

    private LocalDate date(String x) {
        try {
            return x == null || x.isBlank() ? null : LocalDate.parse(x.substring(0, 10));
        } catch (Exception e) {
            throw bad("Date must use yyyy-MM-dd format");
        }
    }

    private Integer integer(Object x) {
        try {
            return x == null ? null : Integer.valueOf(String.valueOf(x));
        } catch (Exception e) {
            return null;
        }
    }

    private int positive(String x, int d) {
        try {
            int n = Integer.parseInt(x);
            return n > 0 ? n : d;
        } catch (Exception e) {
            return d;
        }
    }

    private String text(Object x) {
        return x == null || String.valueOf(x).isBlank() ? null : String.valueOf(x).trim();
    }

    private boolean same(String a, String b) {
        return a != null && b != null && a.trim().equalsIgnoreCase(b.trim());
    }

    private ResponseStatusException bad(String m) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, m);
    }

    private ResponseStatusException notFound(String m) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, m);
    }
}
