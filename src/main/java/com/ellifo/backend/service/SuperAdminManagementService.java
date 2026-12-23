package com.ellifo.backend.service;

import org.springframework.stereotype.Service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.SuperAdminOrganizationDto;
import com.ellifo.backend.dto.SuperAdminStatsDto;
import com.ellifo.backend.dto.SuperAdminUsageDto;
import com.ellifo.backend.dto.SuperAdminOrganizationFeaturesDto;
import com.ellifo.backend.dto.FeatureCatalogItemDto;
import com.ellifo.backend.dto.IdResponseDto;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.SubscriptionStatus;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.repository.OtpRepository;
import com.ellifo.backend.repository.StudentRepository;
import com.ellifo.backend.repository.UserRepository;
import com.ellifo.backend.security.RequiresRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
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
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SuperAdminManagementService {
  private final SuperAdminAuthService authService;
  private final AuthService schoolAuthService;
  private final OtpRepository otps;
  private final OrganizationRepository organizations;
  private final UserRepository users;
  private final StudentRepository students;
  private final UserService userService;
  public String panel() {
    return "super-admin/index";
  }
  @Transactional
  public com.ellifo.backend.dto.SuperAdminOtpRequestedResponseDto requestLoginOtp(LoginOtpRequest request) {
    return authService.requestOtp(request.email());
  }
  @Transactional
  public com.ellifo.backend.dto.SuperAdminOtpVerifiedResponseDto verifyLoginOtp(VerifyOtpRequest request) {
    return authService.verifyOtp(request.email(), request.otp());
  }
  @Transactional(readOnly = true)
  public ApiResponseDto<?> stats() {
    List<Organization> rows = organizations.findAll();
    long active = rows.stream().filter(Organization::isActive).count();
    long studentCount = students.countStudentsGroupedByOrganization().stream()
        .mapToLong(row -> ((Number) row[1]).longValue())
        .sum();
    long teacherCount = users.countTeachersGroupedByOrganization().stream()
        .mapToLong(row -> ((Number) row[1]).longValue())
        .sum();
    SuperAdminStatsDto data = new SuperAdminStatsDto(
        rows.size(), active, rows.size() - active, studentCount, teacherCount);
    return ApiResponseDto.success(data).withExtra("stats", data);
  }
  @Transactional(readOnly = true)
  public ApiResponseDto<List<SuperAdminOrganizationDto>> organizations(String search) {
    String term = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
    List<Organization> allOrganizations = organizations.findAll();
    Map<Integer, Long> studentCounts = students.countStudentsGroupedByOrganization().stream()
        .collect(java.util.stream.Collectors.toMap(
            row -> ((Number) row[0]).intValue(), row -> ((Number) row[1]).longValue()));
    Map<Integer, Long> teacherCounts = users.countTeachersGroupedByOrganization().stream()
        .collect(java.util.stream.Collectors.toMap(
            row -> ((Number) row[0]).intValue(), row -> ((Number) row[1]).longValue()));
    Map<Integer, String> owners = new java.util.LinkedHashMap<>();
    for (Object[] owner : users.findOrganizationOwnerEmails())
      owners.putIfAbsent(((Number) owner[0]).intValue(), (String) owner[1]);
    List<SuperAdminOrganizationDto> data = allOrganizations.stream()
            .filter(
                org ->
                    term.isEmpty()
                        || org.getName().toLowerCase(Locale.ROOT).contains(term)
                        || contains(org.getEmail(), term)
                        || contains(org.getPhone(), term))
            .map(org -> toSuperAdminOrganization(
                org,
                studentCounts.getOrDefault(org.getId(), 0L),
                teacherCounts.getOrDefault(org.getId(), 0L),
                owners.get(org.getId())))
            .toList();
    return ApiResponseDto.success(data).withExtra("organizations", data);
  }
  @Transactional(readOnly = true)
  public ApiResponseDto<SuperAdminUsageDto> usage(Integer id) {
    Organization organization = requireOrganization(id);
    long studentCount = students.countByOrganization_Id(id);
    SuperAdminUsageDto data = new SuperAdminUsageDto(
        id,
        studentCount,
        users.countByOrganization_IdAndRoleIgnoreCase(id, "TEACHER"),
        users.countByOrganization_Id(id),
        organization.getMaxStudents());
    return ApiResponseDto.success(data);
  }
  @Transactional
  public ApiResponseDto<?> toggleStatus(Integer id) {
    Organization organization = requireOrganization(id);
    organization.setActive(!organization.isActive());
    organizations.save(organization);
    return ApiResponseDto.success("Organization status updated", toSuperAdminOrganization(organization));
  }
  @Transactional
  public ApiResponseDto<IdResponseDto> deleteOrganization(Integer id) {
    Organization organization = requireOrganization(id);
    organization.setActive(false);
    organization.setDeletedAt(Instant.now());
    organizations.save(organization);
    return ApiResponseDto.success("Organization deleted", new IdResponseDto(id));
  }
  @Transactional
  public ApiResponseDto<?> extendExpiry(
      Integer id, com.ellifo.backend.dto.SuperAdminExpiryRequestDto body) {
    Organization organization = requireOrganization(id);
    Instant expiry = body.date() != null
        ? java.time.LocalDate.parse(body.date()).atStartOfDay(java.time.ZoneOffset.UTC).toInstant()
        : Instant.now().plus(body.days(), ChronoUnit.DAYS);
    organization.setTrialEndsAt(expiry);
    organization.setSubscriptionStatus(
        body.subscriptionStatus() == null ? organization.getSubscriptionStatus() : body.subscriptionStatus());
    organizations.save(organization);
    return ApiResponseDto.success("Organization expiry updated", toSuperAdminOrganization(organization));
  }
  @Transactional
  public ApiResponseDto<?> updateSubscription(
      Integer id, com.ellifo.backend.dto.SuperAdminSubscriptionRequestDto body) {
    Organization organization = requireOrganization(id);
    organization.setSubscriptionStatus(body.subscriptionStatus());
    organizations.save(organization);
    return ApiResponseDto.success("Subscription updated", toSuperAdminOrganization(organization));
  }
  @Transactional
  public ApiResponseDto<?> resetRolePermissions(
      Integer id, com.ellifo.backend.dto.SuperAdminRoleResetRequestDto body) {
    requireOrganization(id);
    return userService.resetRolePermissions(body.role(), id);
  }
  @Transactional(readOnly = true)
  public ApiResponseDto<SuperAdminOrganizationFeaturesDto> features(Integer id) {
    Organization organization = requireOrganization(id);
    SuperAdminOrganizationFeaturesDto data = new SuperAdminOrganizationFeaturesDto(
        id,
        organization.getFeatures() == null ? Map.of() : organization.getFeatures(),
        organization.getMaxStudents(),
        students.countByOrganization_Id(id));
    return ApiResponseDto.success(data);
  }
  @Transactional
  public ApiResponseDto<?> updateFeatures(
      Integer id, com.ellifo.backend.dto.SuperAdminFeaturesRequestDto body) {
    Organization organization = requireOrganization(id);
    Map<String, Boolean> overrides = body.overrides();
    if (overrides != null) {
      Map<String, Object> normalized = new LinkedHashMap<>();
      overrides.forEach(
          (key, value) -> {
            if (key != null && value != null) normalized.put(key, value);
          });
      organization.setFeatures(normalized);
    }
    if (body.maxStudents() != null) organization.setMaxStudents(body.maxStudents());
    organizations.save(organization);
    return features(id);
  }
  @Transactional(readOnly = true)
  public ApiResponseDto<List<FeatureCatalogItemDto>> featureCatalog() {
    List<FeatureCatalogItemDto> catalog =
        List.of(
            feature("attendance", "Attendance"),
            feature("exams", "Exams"),
            feature("fees", "Fees"),
            feature("homework", "Homework"),
            feature("reports", "Reports"),
            feature("timetable", "Timetable"));
    return ApiResponseDto.success(catalog).withExtra("features", catalog);
  }
  @Transactional
  public ApiResponseDto<?> updateFeatureDefaults(com.ellifo.backend.dto.SuperAdminFeatureDefaultsRequestDto body) {
    Map<String, Object> defaults = body.defaults();
    if (defaults == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "defaults must be an object");
    }
    return ApiResponseDto.success("Feature defaults accepted", defaults);
  }
  @Transactional
  public ApiResponseDto<?> impersonate(Integer id) {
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
    return ApiResponseDto.success(data)
        .withExtra("token", accessToken)
        .withExtra("loginCode", code);
  }

  private Organization requireOrganization(Integer id) {
    return organizations
        .findById(id)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found"));
  }

  private SuperAdminOrganizationDto toSuperAdminOrganization(Organization organization) {
    long teacherCount = users.countByOrganization_IdAndRoleIgnoreCase(organization.getId(), "TEACHER");
    long studentCount = students.countByOrganization_Id(organization.getId());
    String ownerEmail = users.findFirstByOrganization_IdAndRoleIgnoreCaseOrderByIdAsc(
        organization.getId(), "ADMIN").map(User::getEmail).orElse(null);
    return toSuperAdminOrganization(organization, studentCount, teacherCount, ownerEmail);
  }

  private SuperAdminOrganizationDto toSuperAdminOrganization(
      Organization organization, long studentCount, long teacherCount, String ownerEmail) {
    return new SuperAdminOrganizationDto(
        organization.getId(), organization.getName(), organization.getEmail(),
        organization.getPhone(), organization.getCity(), organization.getState(),
        organization.isActive(), organization.getSubscriptionStatus(), organization.getTrialEndsAt(),
        organization.getMaxStudents(), studentCount, teacherCount, ownerEmail);
  }

  private boolean contains(String value, String term) {
    return value != null && value.toLowerCase(Locale.ROOT).contains(term);
  }

  private FeatureCatalogItemDto feature(String key, String label) {
    return new FeatureCatalogItemDto(key, label, label + " module", true);
  }

  public record LoginOtpRequest(@NotBlank @Email String email) {}

  public record VerifyOtpRequest(@NotBlank @Email String email, @NotBlank String otp) {}
}
