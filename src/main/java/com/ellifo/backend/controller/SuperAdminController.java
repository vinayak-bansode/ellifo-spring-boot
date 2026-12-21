package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.SubscriptionStatus;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.repository.OtpRepository;
import com.ellifo.backend.repository.StudentRepository;
import com.ellifo.backend.repository.UserRepository;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.SuperAdminAuthService;
import com.ellifo.backend.service.AuthService;
import com.ellifo.backend.service.UserService;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/super-admin")
@RequiredArgsConstructor
public class SuperAdminController {
    private final SuperAdminAuthService authService;
    private final AuthService schoolAuthService;
    private final OtpRepository otps;
    private final OrganizationRepository organizations;
    private final UserRepository users;
    private final StudentRepository students;
    private final UserService userService;

    @GetMapping({"/panel", "/panel/"})
    public String panel() {
        return "super-admin/index";
    }

    @PostMapping("/login/request-otp")
    public Map<String, Object> requestLoginOtp(@RequestBody LoginOtpRequest request) {
        return authService.requestOtp(request.email());
    }

    @PostMapping("/login/verify-otp")
    public Map<String, Object> verifyLoginOtp(@RequestBody VerifyOtpRequest request) {
        return authService.verifyOtp(request.email(), request.otp());
    }

    @GetMapping("/stats")
    @RequiresRole("SUPER_ADMIN")
    public ApiResponseDto<?> stats() {
        List<Organization> rows = organizations.findAll();
        long active = rows.stream().filter(Organization::isActive).count();
        long studentCount = rows.stream().mapToLong(row -> students.findAllByOrganization_Id(row.getId()).size()).sum();
        long teacherCount = rows.stream().mapToLong(row -> users.findAllByOrganization_Id(row.getId()).stream()
                .filter(user -> "TEACHER".equalsIgnoreCase(user.getRole())).count()).sum();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total_organizations", rows.size());
        data.put("active_organizations", active);
        data.put("inactive_organizations", rows.size() - active);
        data.put("total_students", studentCount);
        data.put("total_teachers", teacherCount);
        return ApiResponseDto.success(data).withExtra("stats", data);
    }

    @GetMapping("/organizations")
    @RequiresRole("SUPER_ADMIN")
    public ApiResponseDto<?> organizations(@RequestParam(required = false) String search) {
        String term = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        List<Map<String, Object>> data = organizations.findAll().stream()
                .filter(org -> term.isEmpty() || org.getName().toLowerCase(Locale.ROOT).contains(term)
                        || contains(org.getEmail(), term) || contains(org.getPhone(), term))
                .map(this::organizationMap)
                .toList();
        return ApiResponseDto.success(data).withExtra("organizations", data);
    }

    @GetMapping("/organizations/{id}/usage")
    @RequiresRole("SUPER_ADMIN")
    public ApiResponseDto<?> usage(@PathVariable Integer id) {
        Organization organization = requireOrganization(id);
        List<?> organizationStudents = students.findAllByOrganization_Id(id);
        List<User> organizationUsers = users.findAllByOrganization_Id(id);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("organization_id", id);
        data.put("student_count", organizationStudents.size());
        data.put("teacher_count", organizationUsers.stream()
                .filter(user -> "TEACHER".equalsIgnoreCase(user.getRole())).count());
        data.put("user_count", organizationUsers.size());
        data.put("max_students", organization.getMaxStudents());
        return ApiResponseDto.success(data);
    }

    @PatchMapping("/organizations/{id}/toggle-status")
    @RequiresRole("SUPER_ADMIN")
    public ApiResponseDto<?> toggleStatus(@PathVariable Integer id) {
        Organization organization = requireOrganization(id);
        organization.setActive(!organization.isActive());
        organizations.save(organization);
        return ApiResponseDto.success("Organization status updated", organizationMap(organization));
    }

    @DeleteMapping("/organizations/{id}")
    @RequiresRole("SUPER_ADMIN")
    public ApiResponseDto<?> deleteOrganization(@PathVariable Integer id) {
        Organization organization = requireOrganization(id);
        organization.setActive(false);
        organization.setDeletedAt(Instant.now());
        organizations.save(organization);
        return ApiResponseDto.success("Organization deleted", Map.of("id", id));
    }

    @PostMapping("/organizations/{id}/extend-expiry")
    @RequiresRole("SUPER_ADMIN")
    public ApiResponseDto<?> extendExpiry(@PathVariable Integer id, @RequestBody Map<String, Object> body) {
        Organization organization = requireOrganization(id);
        Instant expiry;
        if (body.get("date") != null) {
            try {
                expiry = java.time.LocalDate.parse(body.get("date").toString()).atStartOfDay(java.time.ZoneOffset.UTC).toInstant();
            } catch (RuntimeException exception) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid expiry date");
            }
        } else {
            int days;
            try {
                days = Integer.parseInt(String.valueOf(body.get("days")));
            } catch (RuntimeException exception) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide a valid date or number of days");
            }
            if (days < 0 || days > 3650) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Days must be between 0 and 3650");
            expiry = Instant.now().plus(days, ChronoUnit.DAYS);
        }
        organization.setTrialEndsAt(expiry);
        organization.setSubscriptionStatus(subscription(body.get("subscription_status"), organization.getSubscriptionStatus()));
        organizations.save(organization);
        return ApiResponseDto.success("Organization expiry updated", organizationMap(organization));
    }

    @PatchMapping("/organizations/{id}/subscription")
    @RequiresRole("SUPER_ADMIN")
    public ApiResponseDto<?> updateSubscription(@PathVariable Integer id, @RequestBody Map<String, Object> body) {
        Organization organization = requireOrganization(id);
        organization.setSubscriptionStatus(subscription(body.get("subscription_status"), null));
        organizations.save(organization);
        return ApiResponseDto.success("Subscription updated", organizationMap(organization));
    }

    @PostMapping("/organizations/{id}/reset-role-permissions")
    @RequiresRole("SUPER_ADMIN")
    public ApiResponseDto<?> resetRolePermissions(@PathVariable Integer id, @RequestBody Map<String, Object> body) {
        requireOrganization(id);
        Object role = body.get("role");
        if (role == null || role.toString().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Role is required");
        }
        return userService.resetRolePermissions(role.toString(), id);
    }

    @GetMapping("/organizations/{id}/features")
    @RequiresRole("SUPER_ADMIN")
    public ApiResponseDto<?> features(@PathVariable Integer id) {
        Organization organization = requireOrganization(id);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("organization_id", id);
        data.put("overrides", organization.getFeatures() == null ? Map.of() : organization.getFeatures());
        data.put("max_students", organization.getMaxStudents());
        data.put("student_count", students.findAllByOrganization_Id(id).size());
        return ApiResponseDto.success(data);
    }

    @PutMapping("/organizations/{id}/features")
    @RequiresRole("SUPER_ADMIN")
    public ApiResponseDto<?> updateFeatures(@PathVariable Integer id, @RequestBody Map<String, Object> body) {
        Organization organization = requireOrganization(id);
        Object overrides = body.get("overrides");
        if (overrides != null && !(overrides instanceof Map<?, ?>)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "overrides must be an object");
        }
        if (overrides instanceof Map<?, ?> values) {
            Map<String, Object> normalized = new LinkedHashMap<>();
            values.forEach((key, value) -> { if (key != null && value instanceof Boolean) normalized.put(key.toString(), value); });
            organization.setFeatures(normalized);
        }
        if (body.containsKey("max_students")) {
            Object maxStudents = body.get("max_students");
            if (maxStudents == null || maxStudents.toString().isBlank()) {
                organization.setMaxStudents(null);
            } else {
                try {
                    int value = Integer.parseInt(maxStudents.toString());
                    if (value < 0) throw new NumberFormatException();
                    organization.setMaxStudents(value);
                } catch (NumberFormatException exception) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "max_students must be a non-negative integer");
                }
            }
        }
        organizations.save(organization);
        return features(id);
    }

    @GetMapping("/features")
    @RequiresRole("SUPER_ADMIN")
    public ApiResponseDto<?> featureCatalog() {
        List<Map<String, Object>> catalog = List.of(
                feature("attendance", "Attendance"),
                feature("exams", "Exams"),
                feature("fees", "Fees"),
                feature("homework", "Homework"),
                feature("reports", "Reports"),
                feature("timetable", "Timetable"));
        return ApiResponseDto.success(catalog).withExtra("features", catalog);
    }

    @PutMapping("/features/defaults")
    @RequiresRole("SUPER_ADMIN")
    public ApiResponseDto<?> updateFeatureDefaults(@RequestBody Map<String, Object> body) {
        Object defaults = body.get("defaults");
        if (!(defaults instanceof Map<?, ?>)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "defaults must be an object");
        }
        return ApiResponseDto.success("Feature defaults accepted", defaults);
    }

    @PostMapping({"/organizations/{id}/impersonate", "/organizations/{id}/login"})
    @RequiresRole("SUPER_ADMIN")
    public ApiResponseDto<?> impersonate(@PathVariable Integer id) {
        Organization organization = requireOrganization(id);
        User admin = userService.getOrCreateHiddenSuperAdmin(id);
        String code = String.format("%06d", new SecureRandom().nextInt(1_000_000));
        com.ellifo.backend.entity.Otp loginCode = new com.ellifo.backend.entity.Otp();
        loginCode.setEmail(admin.getEmail());
        loginCode.setCode(code);
        loginCode.setOtpType("DIRECT_LOGIN");
        loginCode.setExpiresAt(Instant.now().plus(2, ChronoUnit.MINUTES));
        loginCode.setUser(admin);
        otps.save(loginCode);
        com.ellifo.backend.dto.LoginResponse session = schoolAuthService.impersonatedSession(admin);
        String accessToken = session.token();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("accessToken", accessToken);
        data.put("access_token", accessToken);
        data.put("refreshToken", session.refreshToken());
        data.put("refresh_token", session.refreshToken());
        data.put("user", session.user());
        data.put("organization", session.organization());
        data.put("loginCode", code);
        data.put("loginCodeExpiresIn", 120);
        return ApiResponseDto.success(data).withExtra("token", accessToken).withExtra("loginCode", code);
    }

    private Organization requireOrganization(Integer id) {
        return organizations.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found"));
    }

    private SubscriptionStatus subscription(Object value, SubscriptionStatus fallback) {
        if (value == null) {
            if (fallback != null) return fallback;
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "subscription_status is required");
        }
        try {
            return SubscriptionStatus.valueOf(value.toString().trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid subscription status");
        }
    }

    private Map<String, Object> organizationMap(Organization organization) {
        List<com.ellifo.backend.entity.User> organizationUsers = users.findAllByOrganization_Id(organization.getId());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", organization.getId());
        data.put("name", organization.getName());
        data.put("email", organization.getEmail());
        data.put("phone", organization.getPhone());
        data.put("city", organization.getCity());
        data.put("state", organization.getState());
        data.put("is_active", organization.isActive());
        data.put("subscription_status", organization.getSubscriptionStatus());
        data.put("trial_ends_at", organization.getTrialEndsAt());
        data.put("max_students", organization.getMaxStudents());
        data.put("student_count", students.findAllByOrganization_Id(organization.getId()).size());
        data.put("teacher_count", organizationUsers.stream().filter(user -> "TEACHER".equalsIgnoreCase(user.getRole())).count());
        data.put("owner_email", organizationUsers.stream().filter(user -> "ADMIN".equalsIgnoreCase(user.getRole()))
                .map(com.ellifo.backend.entity.User::getEmail).findFirst().orElse(null));
        return data;
    }

    private boolean contains(String value, String term) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(term);
    }

    private Map<String, Object> feature(String key, String label) {
        return Map.of("key", key, "label", label, "description", label + " module", "enabled_by_default", true);
    }

    public record LoginOtpRequest(@NotBlank @Email String email) {}
    public record VerifyOtpRequest(@NotBlank @Email String email, @NotBlank String otp) {}
}
