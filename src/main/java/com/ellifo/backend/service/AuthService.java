package com.ellifo.backend.service;

import com.ellifo.backend.component.EmailComponent;
import com.ellifo.backend.dto.GoogleLoginRequest;
import com.ellifo.backend.dto.LoginRequest;
import com.ellifo.backend.dto.LoginResponse;
import com.ellifo.backend.dto.OtpRequest;
import com.ellifo.backend.dto.RegisterRequest;
import com.ellifo.backend.dto.RegisterResponse;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.AcademicYear;
import com.ellifo.backend.entity.AcademicYearStatus;
import com.ellifo.backend.entity.Otp;
import com.ellifo.backend.entity.RefreshToken;
import com.ellifo.backend.entity.SubscriptionStatus;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.repository.AcademicYearRepository;
import com.ellifo.backend.repository.OtpRepository;
import com.ellifo.backend.repository.RefreshTokenRepository;
import com.ellifo.backend.repository.UserRepository;
import jakarta.mail.MessagingException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Year;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {
  private final UserService userService;
  private final AccessibleDataService accessibleDataService;
  private final PasswordEncoder passwordEncoder;
  private final JwtService jwtService;
  private final String dummyHash;
  private final RestClient restClient = RestClient.create();
  @Value("${app.google.client-id:}")
  private String googleClientId;
  private final UserRepository userRepository;
  private final OrganizationRepository organizationRepository;
  private final AcademicYearRepository academicYearRepository;
  private final RefreshTokenRepository refreshTokenRepository;
  private final OtpRepository otpRepository;
  private final EmailComponent emailComponent;

  public AuthService(
      UserService userService,
      AccessibleDataService accessibleDataService,
      PasswordEncoder passwordEncoder,
      JwtService jwtService,
      UserRepository userRepository,
      OrganizationRepository organizationRepository,
      AcademicYearRepository academicYearRepository,
      RefreshTokenRepository refreshTokenRepository,
      OtpRepository otpRepository,
      EmailComponent emailComponent) {
    this.userService = userService;
    this.accessibleDataService = accessibleDataService;
    this.passwordEncoder = passwordEncoder;
    this.jwtService = jwtService;
    this.userRepository = userRepository;
    this.organizationRepository = organizationRepository;
    this.academicYearRepository = academicYearRepository;
    this.refreshTokenRepository = refreshTokenRepository;
    this.otpRepository = otpRepository;
    this.emailComponent = emailComponent;
    this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
  }

  @Transactional
  public RegisterResponse register(RegisterRequest request) {
    RegisterRequest.UserInput userInput = request.user();
    RegisterRequest.OrganizationInput organizationInput = request.organization();
    String email = userInput.email().trim().toLowerCase();
    String slug = organizationInput.slug();
    if (slug == null || !slug.matches("[a-z0-9][a-z0-9-]{0,4}[a-z0-9]")) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
          "School code must be 2–6 lowercase letters, numbers, or internal hyphens");
    }
    validateRegistrationUniqueness(email, organizationInput.slug());
    Organization organization = createOrganization(organizationInput);
    organization.setEmail(email);
    organization.setPhone(blankToNull(userInput.phone()));
    organizationRepository.save(organization);
    AcademicYear academicYear = createDefaultAcademicYear(organization);
    organization.setCurrentAcademicYear(academicYear);
    organizationRepository.save(organization);
    User user = createAdministrator(userInput, email, organization);
    Map<String, Object> userData = registrationUserData(user, organization);
    Map<String, Object> organizationData = registrationOrganizationData(organization);
    String token = jwtService.issue(user, accessibleDataService.resolve(user)).accessToken();
    String refreshToken = createRefreshToken(user);
    return new RegisterResponse(
        true, organizationData, "Registration successful", userData, token, refreshToken);
  }

  /** Creates the initial current academic year required by the registered school's dashboard. */
  private AcademicYear createDefaultAcademicYear(Organization organization) {
    int startYear = Year.now().getValue();
    AcademicYear academicYear = new AcademicYear();
    academicYear.setOrganization(organization);
    academicYear.setName(startYear + "-" + (startYear + 1));
    academicYear.setStartDate(LocalDate.of(startYear, 4, 1));
    academicYear.setEndDate(LocalDate.of(startYear + 1, 3, 31));
    academicYear.setCurrent(true);
    academicYear.setActive(true);
    academicYear.setStatus(AcademicYearStatus.Active);
    return academicYearRepository.save(academicYear);
  }

  /** Rejects duplicate registration identifiers before creating either entity. */
  private void validateRegistrationUniqueness(String email, String slug) {
    if (userRepository.existsByEmailIgnoreCase(email)) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered");
    }
    if (slug != null && !slug.isBlank() && organizationRepository.existsBySlugIgnoreCase(slug.trim())) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Organization slug is already registered");
    }
  }

  /** Creates a school organization with the trial defaults used for a new registration. */
  private Organization createOrganization(RegisterRequest.OrganizationInput input) {
    Organization organization = new Organization();
    organization.setName(input.name().trim());
    organization.setSlug(blankToNull(input.slug()));
    organization.setWebsite(blankToNull(input.website()));
    organization.setCity(blankToNull(input.city()));
    organization.setState(blankToNull(input.state()));
    organization.setCountry(blankToNull(input.country()));
    organization.setPostalCode(blankToNull(input.postalCode()));
    organization.setUdiseCode(blankToNull(input.udiseCode()));
    organization.setOrganizationType(
        blankToNull(input.organizationType()) == null
            ? "SCHOOL"
            : input.organizationType().trim().toUpperCase());
    organization.setExtraData(input.extraData());
    organization.setTrial(true);
    organization.setSubscriptionStatus(SubscriptionStatus.TRIAL);
    organization.setTrialEndsAt(Instant.now().plus(14, ChronoUnit.DAYS));
    return organizationRepository.save(organization);
  }

  /** Persists the initial active administrator for a newly registered organization. */
  private User createAdministrator(
      RegisterRequest.UserInput input, String email, Organization organization) {
    User user = new User();
    user.setFirstName(input.firstName().trim());
    user.setLastName(input.lastName().trim());
    user.setEmail(email);
    user.setPassword(passwordEncoder.encode(input.password()));
    user.setPhone(blankToNull(input.phone()));
    user.setUserType("SCHOOL");
    user.setOrganization(organization);
    user.setRole("ADMIN");
    user.setVerified(true);
    user.setActive(true);
    return userRepository.save(user);
  }

  /** Shapes the initial administrator data returned by registration. */
  private Map<String, Object> registrationUserData(User user, Organization organization) {
    Map<String, Object> userData = new LinkedHashMap<>();
    userData.put("id", user.getId());
    userData.put("first_name", user.getFirstName());
    userData.put("last_name", user.getLastName());
    userData.put("email", user.getEmail());
    userData.put("phone", user.getPhone());
    userData.put("role", user.getRole());
    userData.put("permissions", user.getPermissions());
    userData.put("organization_id", organization.getId());
    userData.put("is_active", user.isActive());
    userData.put("is_verified", user.isVerified());
    userData.put("createdAt", user.getCreatedAt());
    return userData;
  }

  /** Shapes the organization data returned by registration. */
  private Map<String, Object> registrationOrganizationData(Organization organization) {
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("id", organization.getId());
    data.put("name", organization.getName());
    data.put("email", organization.getEmail());
    data.put("phone", organization.getPhone());
    data.put("slug", organization.getSlug());
    data.put("website", organization.getWebsite());
    data.put("city", organization.getCity());
    data.put("state", organization.getState());
    data.put("country", organization.getCountry());
    data.put("postal_code", organization.getPostalCode());
    data.put("organization_type", organization.getOrganizationType());
    data.put("current_academic_year_id", organization.getCurrentAcademicYear() == null
        ? null : organization.getCurrentAcademicYear().getId());
    data.put("udise_code", organization.getUdiseCode());
    data.put("extra_data", organization.getExtraData());
    data.put("is_active", organization.isActive());
    data.put("is_trial", organization.getTrial());
    data.put("trial_ends_at", organization.getTrialEndsAt());
    data.put("subscription_status", organization.getSubscriptionStatus());
    data.put("createdAt", organization.getCreatedAt());
    data.put("updatedAt", organization.getUpdatedAt());
    return data;
  }

  private static String blankToNull(String value) {
    return value == null || value.isBlank() ? null : value.trim();
  }

  @Transactional
  public LoginResponse login(LoginRequest request) {
    String email = request.email().trim();
    List<User> matches =
        request.organizationId() == null
            ? userRepository.findAllByEmailIgnoreCase(email)
            : userRepository.findAllByOrganization_IdAndEmailIgnoreCase(
                request.organizationId(), email);
    List<User> validUsers =
        matches.stream()
            .filter(
                user ->
                    request.password().getBytes(StandardCharsets.UTF_8).length <= 72
                        && passwordEncoder.matches(request.password(), user.getPassword()))
            .toList();
    return completeLogin(validUsers, request.organizationId());
  }

  @Transactional
  public LoginResponse googleLogin(GoogleLoginRequest request) {
    String email = null;
    try {
      Map<?, ?> profile;
      if (request.accessToken() != null && !request.accessToken().isBlank()) {
        profile =
            restClient
                .get()
                .uri("https://www.googleapis.com/oauth2/v3/userinfo")
                .headers(headers -> headers.setBearerAuth(request.accessToken()))
                .retrieve()
                .body(Map.class);
      } else if (request.idToken() != null && !request.idToken().isBlank()) {
        profile =
            restClient
                .get()
                .uri(
                    uri ->
                        uri.scheme("https")
                            .host("oauth2.googleapis.com")
                            .path("tokeninfo")
                            .queryParam("id_token", request.idToken())
                            .build())
                .retrieve()
                .body(Map.class);
        if (googleClientId != null && !googleClientId.isBlank()
            && (profile == null || !googleClientId.equals(profile.get("aud"))))
          return LoginResponse.failed("Invalid Google token");
      } else {
        return LoginResponse.failed("No Google token provided");
      }
      if (profile != null && (Boolean.TRUE.equals(profile.get("email_verified"))
          || "true".equals(profile.get("email_verified")))) {
        Object address = profile.get("email");
        if (address instanceof String value && !value.isBlank()) email = value;
      }
    } catch (Exception exception) {
      return LoginResponse.failed("Invalid Google token");
    }
    if (email == null) {
      return LoginResponse.failed("Google account has no verified email");
    }
    List<User> matches =
        request.organizationId() == null
            ? userRepository.findAllByEmailIgnoreCase(email)
            : userRepository.findAllByOrganization_IdAndEmailIgnoreCase(
                request.organizationId(), email);
    return completeLogin(matches, request.organizationId());
  }

  private LoginResponse completeLogin(List<User> users, Integer organizationId) {
    if (users.isEmpty()) {
      return LoginResponse.failed("Invalid email or password");
    }
    if (organizationId == null && users.size() > 1) {
      return LoginResponse.selection(loginOrganizationOptions(users));
    }

    User user = findLoginUser(users, organizationId);
    if (user == null || !userService.canAccess(user)) {
      return LoginResponse.failed("Invalid email or password");
    }

    return successfulLogin(user);
  }

  /** Builds the organization choices returned when an email belongs to multiple schools. */
  private List<Map<String, Object>> loginOrganizationOptions(List<User> users) {
    return users.stream()
        .map(user -> {
          Map<String, Object> option = new LinkedHashMap<>();
          option.put("user_id", user.getId());
          option.put("organization_id", user.getOrganization().getId());
          option.put("organization_name", user.getOrganization().getName());
          option.put("role", user.getRole());
          return option;
        })
        .toList();
  }

  /** Selects the user for the requested organization, when the login supplied one. */
  private User findLoginUser(List<User> users, Integer organizationId) {
    if (organizationId == null) return users.get(0);
    return users.stream()
        .filter(candidate -> candidate.getOrganization() != null
            && organizationId.equals(candidate.getOrganization().getId()))
        .findFirst()
        .orElse(null);
  }

  /** Creates the authenticated response after the user has passed access checks. */
  private LoginResponse successfulLogin(User user) {
    user.setLastLogin(Instant.now());
    Map<String, Object> userData = loginUserData(user);
    Map<String, Object> organizationData = loginOrganizationData(user.getOrganization());
    String token = jwtService.issue(user, accessibleDataService.resolve(user)).accessToken();
    String refreshToken = createRefreshToken(user);
    return new LoginResponse(
        true,
        null,
        token,
        refreshToken,
        userData,
        organizationData.isEmpty() ? null : organizationData,
        false,
        null);
  }

  /** Shapes user identity and account status returned after login. */
  private Map<String, Object> loginUserData(User user) {
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("id", user.getId());
    data.put("first_name", user.getFirstName());
    data.put("last_name", user.getLastName());
    data.put("email", user.getEmail());
    data.put("phone", user.getPhone());
    data.put("role", user.getRole());
    data.put("permissions", user.getPermissions());
    data.put("organization_id", user.getOrganization() == null ? null : user.getOrganization().getId());
    data.put("is_active", user.isActive());
    data.put("last_login", user.getLastLogin());
    data.put("is_verified", user.isVerified());
    data.put("must_change_password", user.isMustChangePassword());
    return data;
  }

  /** Shapes organization details returned by login when the user has an organization. */
  private Map<String, Object> loginOrganizationData(Organization organization) {
    Map<String, Object> data = new LinkedHashMap<>();
    if (organization != null) {
      data.put("id", organization.getId());
      data.put("name", organization.getName());
      data.put("slug", organization.getSlug());
      data.put("organization_type", organization.getOrganizationType());
      data.put("is_active", organization.isActive());
    }
    return data;
  }

  @Transactional
  public LoginResponse refresh(String oldToken) {
    RefreshToken stored =
        refreshTokenRepository
            .findByTokenAndRevokedFalse(oldToken)
            .orElseThrow(
                () ->
                    new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token"));
    if (!stored.getExpiresAt().isAfter(Instant.now()) || !userService.canAccess(stored.getUser())) {
      stored.setRevoked(true);
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token expired");
    }
    User user = stored.getUser();
    String accessToken = jwtService.issue(user, accessibleDataService.resolve(user)).accessToken();
    return LoginResponse.tokens(accessToken, oldToken);
  }

  @Transactional
  public Map<String, Object> changePassword(
      Integer userId, com.ellifo.backend.dto.ChangePasswordRequest request) {
    String currentPassword = request.currentPassword();
    String newPassword = request.newPassword();
    if (newPassword == null || newPassword.length() < 8)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "New password must be at least 8 characters");
    if (newPassword.equals(currentPassword))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "New password must be different from the current one");
    User user = userRepository.findById(userId)
        .filter(User::isActive)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    if (!passwordEncoder.matches(currentPassword == null ? "" : currentPassword, user.getPassword()))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
    user.setPassword(passwordEncoder.encode(newPassword));
    user.setMustChangePassword(false);
    userRepository.save(user);
    String token = jwtService.issue(user, accessibleDataService.resolve(user)).accessToken();
    return Map.of("success", true, "message", "Password changed successfully",
        "token", token, "refreshToken", createRefreshToken(user));
  }

  @Transactional
  public LoginResponse impersonatedSession(User user) {
    if (user == null || !user.isActive() || user.getOrganization() == null) {
      throw new ResponseStatusException(
          HttpStatus.UNAUTHORIZED, "Impersonated account is unavailable");
    }
    user.setLastLogin(Instant.now());
    Organization organization = user.getOrganization();
    Map<String, Object> userData = new LinkedHashMap<>();
    userData.put("id", user.getId());
    userData.put("first_name", user.getFirstName());
    userData.put("last_name", user.getLastName());
    userData.put("email", user.getEmail());
    userData.put("phone", user.getPhone());
    userData.put("role", user.getRole());
    userData.put("permissions", user.getPermissions());
    userData.put("organization_id", organization.getId());
    userData.put("is_active", user.isActive());
    Map<String, Object> organizationData = new LinkedHashMap<>();
    organizationData.put("id", organization.getId());
    organizationData.put("name", organization.getName());
    organizationData.put("slug", organization.getSlug());
    organizationData.put("organization_type", organization.getOrganizationType());
    organizationData.put("is_active", organization.isActive());
    return new LoginResponse(
        true,
        null,
        jwtService.issue(user, accessibleDataService.resolve(user)).accessToken(),
        createRefreshToken(user),
        userData,
        organizationData,
        false,
        null);
  }

  @Transactional
  public LoginResponse exchangeDirectLoginCode(String rawCode) {
    String code = rawCode == null ? "" : rawCode.trim();
    Otp loginCode = otpRepository
        .findFirstByCodeAndOtpTypeAndUsedFalseAndExpiresAtAfterOrderByCreatedAtDesc(
            code, "DIRECT_LOGIN", Instant.now())
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
            "Login link is invalid or has expired. Open it again from the admin panel."));
    loginCode.setUsed(true);
    return impersonatedSession(loginCode.getUser());
  }

  private String createRefreshToken(User user) {
    RefreshToken refreshToken = new RefreshToken();
    refreshToken.setUser(user);
    refreshToken.setToken(UUID.randomUUID().toString());
    refreshToken.setExpiresAt(jwtService.refreshTokenExpiresAt());
    refreshToken.setRevoked(false);
    refreshTokenRepository.save(refreshToken);
    return refreshToken.getToken();
  }

  @Transactional
  public Map<String, Object> sendOtp(OtpRequest request) {
    String email = request.email().trim().toLowerCase();
    String otpType = normalizeOtpType(request.type());
    List<User> accounts = request.organizationId() == null || !"PASSWORD_RESET".equals(otpType)
        ? userRepository.findAllByEmailIgnoreCase(email)
        : userRepository.findAllByOrganization_IdAndEmailIgnoreCase(request.organizationId(), email);
    if ("PASSWORD_RESET".equals(otpType) && accounts.size() > 1) {
      return Map.of("success", false, "message", "Select your school to reset your password.");
    }
    User user = accounts.stream().findFirst().orElse(null);
    if ("ACCOUNT_VERIFICATION".equals(otpType) && user != null) {
      return Map.of("success", false, "message", "Email is already registered.");
    }
    if ("PASSWORD_RESET".equals(otpType) && user == null) {
      return Map.of("success", false, "message", "No account found with this email address.");
    }
    String code = String.format("%04d", new java.security.SecureRandom().nextInt(10000));
    Otp otp = new Otp();
    otp.setEmail(email);
    otp.setCode(code);
    otp.setOtpType(otpType);
    otp.setExpiresAt(Instant.now().plus(10, ChronoUnit.MINUTES));
    otp.setUser(user);
    otpRepository.save(otp);
    try {
      if ("ACCOUNT_VERIFICATION".equals(otpType)) {
        emailComponent.send(
            email, "Verify your email", "mail/account-verification", Map.of("otp", code));
      } else {
        emailComponent.send(
            email,
            "Password Reset OTP",
            "mail/forgot-password",
            Map.of(
                "userName",
                user.getFirstName() + " " + user.getLastName(),
                "otp",
                code,
                "schoolName",
                user.getOrganization() == null ? "School ERP" : user.getOrganization().getName()));
      }
    } catch (MessagingException exception) {
      throw new IllegalStateException("Failed to send OTP", exception);
    }
    return Map.of("success", true, "message", "OTP sent to your email.");
  }

  @Transactional(readOnly = true)
  public Map<String, Object> verifyPasswordOtp(OtpRequest request) {
    String otpType = normalizeOtpType(request.type());
    boolean valid =
        request.providedCode() != null
            && otpRepository
                .findFirstByEmailIgnoreCaseAndCodeAndOtpTypeAndUsedFalseAndExpiresAtAfterOrderByCreatedAtDesc(
                    request.email().trim(),
                    request.providedCode().trim(),
                    otpType,
                    Instant.now())
                .filter(otp -> !"PASSWORD_RESET".equals(otpType)
                    || matchesResetOrganization(otp, request.organizationId()))
                .isPresent();
    return valid
        ? Map.of("success", true, "message", "OTP verified successfully")
        : Map.of("success", false, "message", "Invalid or expired OTP");
  }

  private boolean matchesResetOrganization(Otp otp, Integer organizationId) {
    return organizationId == null || (otp.getUser() != null
        && otp.getUser().getOrganization() != null
        && organizationId.equals(otp.getUser().getOrganization().getId()));
  }

  private String normalizeOtpType(String rawType) {
    if (rawType == null || rawType.isBlank()) return "PASSWORD_RESET";
    String type = rawType.trim().toUpperCase();
    if ("REGISTRATION".equals(type)) return "ACCOUNT_VERIFICATION";
    if (!"ACCOUNT_VERIFICATION".equals(type) && !"PASSWORD_RESET".equals(type)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported OTP type");
    }
    return type;
  }

  @Transactional
  public Map<String, Object> resetPassword(OtpRequest request) {
    if (request.newPassword() == null || request.newPassword().length() < 6) {
      return Map.of("success", false, "message", "Password must be at least 6 characters");
    }
    Otp otp =
        request.providedCode() == null
            ? null
            : otpRepository
                .findFirstByEmailIgnoreCaseAndCodeAndOtpTypeAndUsedFalseAndExpiresAtAfterOrderByCreatedAtDesc(
                    request.email().trim(),
                    request.providedCode().trim(),
                    "PASSWORD_RESET",
                    Instant.now())
                .orElse(null);
    if (otp == null || !matchesResetOrganization(otp, request.organizationId()))
      return Map.of("success", false, "message", "Invalid or expired OTP");
    User user = otp.getUser();
    if (user == null || !user.getEmail().equalsIgnoreCase(request.email().trim())) {
      return Map.of("success", false, "message", "Invalid or expired OTP");
    }
    user.setPassword(passwordEncoder.encode(request.newPassword()));
    user.setMustChangePassword(false);
    otp.setUsed(true);
    return Map.of("success", true, "message", "Password reset successfully");
  }
}
