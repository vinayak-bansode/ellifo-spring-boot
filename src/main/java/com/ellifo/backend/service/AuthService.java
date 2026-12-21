package com.ellifo.backend.service;

import com.ellifo.backend.dto.LoginRequest;
import com.ellifo.backend.dto.LoginResponse;
import com.ellifo.backend.dto.GoogleLoginRequest;
import com.ellifo.backend.dto.OtpRequest;
import com.ellifo.backend.component.EmailComponent;
import com.ellifo.backend.dto.RegisterRequest;
import com.ellifo.backend.dto.RegisterResponse;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.Otp;
import com.ellifo.backend.entity.RefreshToken;
import com.ellifo.backend.entity.SubscriptionStatus;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.repository.UserRepository;
import com.ellifo.backend.repository.RefreshTokenRepository;
import com.ellifo.backend.repository.OtpRepository;
import jakarta.mail.MessagingException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.List;
import org.springframework.web.client.RestClient;

@Service
public class AuthService {
    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final String dummyHash;
    private final RestClient restClient = RestClient.create();
    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final OtpRepository otpRepository;
    private final EmailComponent emailComponent;

    public AuthService(UserService userService, PasswordEncoder passwordEncoder, JwtService jwtService,
            UserRepository userRepository, OrganizationRepository organizationRepository,
            RefreshTokenRepository refreshTokenRepository, OtpRepository otpRepository,
            EmailComponent emailComponent) {
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.organizationRepository = organizationRepository;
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

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered");
        }
        if (organizationInput.slug() != null && !organizationInput.slug().isBlank()
                && organizationRepository.existsBySlugIgnoreCase(organizationInput.slug().trim())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Organization slug is already registered");
        }

        Organization organization = new Organization();
        organization.setName(organizationInput.name().trim());
        organization.setSlug(blankToNull(organizationInput.slug()));
        organization.setWebsite(blankToNull(organizationInput.website()));
        organization.setCity(blankToNull(organizationInput.city()));
        organization.setState(blankToNull(organizationInput.state()));
        organization.setCountry(blankToNull(organizationInput.country()));
        organization.setPostalCode(blankToNull(organizationInput.postalCode()));
        organization.setUdiseCode(blankToNull(organizationInput.udiseCode()));
        organization.setOrganizationType(blankToNull(organizationInput.organizationType()) == null
                ? "SCHOOL"
                : organizationInput.organizationType().trim().toUpperCase());
        organization.setExtraData(organizationInput.extraData());
        organization.setTrial(true);
        organization.setSubscriptionStatus(SubscriptionStatus.TRIAL);
        organization.setTrialEndsAt(Instant.now().plus(14, ChronoUnit.DAYS));
        organization = organizationRepository.save(organization);

        User user = new User();
        user.setFirstName(userInput.firstName().trim());
        user.setLastName(userInput.lastName().trim());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(userInput.password()));
        user.setPhone(blankToNull(userInput.phone()));
        user.setUserType("SCHOOL");
        user.setOrganization(organization);
        user.setRole("ADMIN");
        user.setActive(true);
        user = userRepository.save(user);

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
        userData.put("createdAt", user.getCreatedAt());

        Map<String, Object> organizationData = new LinkedHashMap<>();
        organizationData.put("id", organization.getId());
        organizationData.put("name", organization.getName());
        organizationData.put("slug", organization.getSlug());
        organizationData.put("website", organization.getWebsite());
        organizationData.put("city", organization.getCity());
        organizationData.put("state", organization.getState());
        organizationData.put("country", organization.getCountry());
        organizationData.put("postal_code", organization.getPostalCode());
        organizationData.put("organization_type", organization.getOrganizationType());
        organizationData.put("udise_code", organization.getUdiseCode());
        organizationData.put("extra_data", organization.getExtraData());
        organizationData.put("is_active", organization.isActive());
        organizationData.put("is_trial", organization.getTrial());
        organizationData.put("trial_ends_at", organization.getTrialEndsAt());
        organizationData.put("subscription_status", organization.getSubscriptionStatus());
        organizationData.put("createdAt", organization.getCreatedAt());
        organizationData.put("updatedAt", organization.getUpdatedAt());

        String token = jwtService.issue(user).accessToken();
        String refreshToken = createRefreshToken(user);
        return new RegisterResponse(true, organizationData, "Registration successful", userData, token, refreshToken);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {
        String email = request.email().trim();
        List<User> matches = request.organizationId() == null
                ? userRepository.findAllByEmailIgnoreCase(email)
                : userRepository.findAllByOrganization_IdAndEmailIgnoreCase(request.organizationId(), email);
        List<User> validUsers = matches.stream()
                .filter(user -> request.password().getBytes(StandardCharsets.UTF_8).length <= 72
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
                profile = restClient.get().uri("https://www.googleapis.com/oauth2/v3/userinfo")
                        .headers(headers -> headers.setBearerAuth(request.accessToken()))
                        .retrieve().body(Map.class);
            } else if (request.idToken() != null && !request.idToken().isBlank()) {
                profile = restClient.get().uri(uri -> uri
                        .scheme("https").host("oauth2.googleapis.com").path("tokeninfo")
                        .queryParam("id_token", request.idToken()).build())
                        .retrieve().body(Map.class);
            } else {
                return LoginResponse.failed("No Google token provided");
            }
            if (profile != null && Boolean.TRUE.equals(profile.get("email_verified"))) {
                email = String.valueOf(profile.get("email"));
            }
        } catch (Exception exception) {
            return LoginResponse.failed("Invalid Google token");
        }
        if (email == null) {
            return LoginResponse.failed("Google account has no verified email");
        }
        List<User> matches = request.organizationId() == null
                ? userRepository.findAllByEmailIgnoreCase(email)
                : userRepository.findAllByOrganization_IdAndEmailIgnoreCase(request.organizationId(), email);
        return completeLogin(matches, request.organizationId());
    }

    private LoginResponse completeLogin(List<User> users, Integer organizationId) {
        if (users.isEmpty()) {
            return LoginResponse.failed("Invalid email or password");
        }
        if (organizationId == null && users.size() > 1) {
            List<Map<String, Object>> organizations = users.stream().map(user -> {
                Map<String, Object> option = new LinkedHashMap<>();
                option.put("user_id", user.getId());
                option.put("organization_id", user.getOrganization().getId());
                option.put("organization_name", user.getOrganization().getName());
                option.put("role", user.getRole());
                return option;
            }).toList();
            return LoginResponse.selection(organizations);
        }

        User user = organizationId == null ? users.get(0)
                : users.stream()
                        .filter(candidate -> candidate.getOrganization() != null
                                && organizationId.equals(candidate.getOrganization().getId()))
                        .findFirst().orElse(null);
        if (user == null || !userService.canAccess(user)) {
            return LoginResponse.failed("Invalid email or password");
        }

        user.setLastLogin(Instant.now());
        Map<String, Object> userData = new LinkedHashMap<>();
        userData.put("id", user.getId());
        userData.put("first_name", user.getFirstName());
        userData.put("last_name", user.getLastName());
        userData.put("email", user.getEmail());
        userData.put("phone", user.getPhone());
        userData.put("role", user.getRole());
        userData.put("permissions", user.getPermissions());
        userData.put("organization_id", user.getOrganization() == null ? null : user.getOrganization().getId());
        userData.put("is_active", user.isActive());
        userData.put("last_login", user.getLastLogin());
        userData.put("is_verified", user.isVerified());
        userData.put("must_change_password", user.isMustChangePassword());
        Organization organization = user.getOrganization();
        Map<String, Object> organizationData = new LinkedHashMap<>();
        if (organization != null) {
            organizationData.put("id", organization.getId());
            organizationData.put("name", organization.getName());
            organizationData.put("slug", organization.getSlug());
            organizationData.put("organization_type", organization.getOrganizationType());
            organizationData.put("is_active", organization.isActive());
        }
        String token = jwtService.issue(user).accessToken();
        String refreshToken = createRefreshToken(user);
        return new LoginResponse(true, null, token, refreshToken, userData,
                organizationData.isEmpty() ? null : organizationData, false, null);
    }

    @Transactional
    public LoginResponse refresh(String oldToken) {
        RefreshToken stored = refreshTokenRepository.findByTokenAndRevokedFalse(oldToken)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token"));
        if (!stored.getExpiresAt().isAfter(Instant.now()) || !stored.getUser().isActive()) {
            stored.setRevoked(true);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token expired");
        }
        User user = stored.getUser();
        stored.setRevoked(true);
        String accessToken = jwtService.issue(user).accessToken();
        String refreshToken = createRefreshToken(user);
        return LoginResponse.tokens(accessToken, refreshToken);
    }

    @Transactional
    public LoginResponse impersonatedSession(User user) {
        if (user == null || !user.isActive() || user.getOrganization() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Impersonated account is unavailable");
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
        return new LoginResponse(true, null, jwtService.issue(user).accessToken(), createRefreshToken(user),
                userData, organizationData, false, null);
    }

    private String createRefreshToken(User user) {
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUser(user);
        refreshToken.setToken(UUID.randomUUID().toString());
        refreshToken.setExpiresAt(Instant.now().plus(7, ChronoUnit.DAYS));
        refreshToken.setRevoked(false);
        refreshTokenRepository.save(refreshToken);
        return refreshToken.getToken();
    }

    @Transactional
    public Map<String, Object> sendPasswordOtp(String rawEmail) {
        String email = rawEmail.trim().toLowerCase();
        User user = userRepository.findAllByEmailIgnoreCase(email).stream().findFirst().orElse(null);
        if (user == null) {
            return Map.of("success", false, "message", "No account found with this email address.");
        }
        String code = String.format("%04d", new java.security.SecureRandom().nextInt(10000));
        Otp otp = new Otp();
        otp.setEmail(email);
        otp.setCode(code);
        otp.setOtpType("PASSWORD_RESET");
        otp.setExpiresAt(Instant.now().plus(10, ChronoUnit.MINUTES));
        otp.setUser(user);
        otpRepository.save(otp);
        try {
            emailComponent.send(email, "Password Reset OTP", "mail/forgot-password", Map.of(
                    "userName", user.getFirstName() + " " + user.getLastName(),
                    "otp", code,
                    "schoolName", user.getOrganization() == null ? "School ERP" : user.getOrganization().getName()));
        } catch (MessagingException exception) {
            throw new IllegalStateException("Failed to send password reset OTP", exception);
        }
        return Map.of("success", true, "message", "OTP sent to your registered email.");
    }

    @Transactional(readOnly = true)
    public Map<String, Object> verifyPasswordOtp(OtpRequest request) {
        boolean valid = request.providedCode() != null && otpRepository
                .findFirstByEmailIgnoreCaseAndCodeAndOtpTypeAndUsedFalseAndExpiresAtAfterOrderByCreatedAtDesc(
                        request.email().trim(), request.providedCode().trim(), "PASSWORD_RESET", Instant.now())
                .isPresent();
        return valid ? Map.of("success", true, "message", "OTP verified successfully")
                : Map.of("success", false, "message", "Invalid or expired OTP");
    }

    @Transactional
    public Map<String, Object> resetPassword(OtpRequest request) {
        if (request.newPassword() == null || request.newPassword().length() < 6) {
            return Map.of("success", false, "message", "Password must be at least 6 characters");
        }
        Otp otp = request.providedCode() == null ? null
                : otpRepository
                        .findFirstByEmailIgnoreCaseAndCodeAndOtpTypeAndUsedFalseAndExpiresAtAfterOrderByCreatedAtDesc(
                                request.email().trim(), request.providedCode().trim(), "PASSWORD_RESET", Instant.now())
                        .orElse(null);
        if (otp == null)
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
