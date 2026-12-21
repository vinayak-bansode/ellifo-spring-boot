package com.ellifo.backend.service;

import com.ellifo.backend.component.EmailComponent;
import com.ellifo.backend.entity.Otp;
import com.ellifo.backend.repository.OtpRepository;
import jakarta.mail.MessagingException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class SuperAdminAuthService {
    private static final String OTP_TYPE = "SUPER_ADMIN_LOGIN";
    private final OtpRepository otpRepository;
    private final EmailComponent emailComponent;
    private final JwtService jwtService;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${app.super-admin.emails:}")
    private String configuredEmails;

    @Value("${app.super-admin.secret:}")
    private String loginSecret;

    @Transactional
    public Map<String, Object> requestOtp(String rawEmail) {
        requireConfigured();
        String email = normalize(rawEmail);
        if (!allowedEmails().contains(email)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This email is not allowed to sign in");
        }

        String code = String.format("%06d", secureRandom.nextInt(1_000_000));
        Otp otp = new Otp();
        otp.setEmail(email);
        otp.setCode(code);
        otp.setOtpType(OTP_TYPE);
        otp.setExpiresAt(Instant.now().plus(10, ChronoUnit.MINUTES));
        otpRepository.save(otp);
        try {
            emailComponent.send(email, "Super Admin Login Code", "mail/super-admin-otp", Map.of("otp", code));
        } catch (MessagingException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not send login code");
        }
        return Map.of("success", true, "message", "A login code was sent to your email");
    }

    @Transactional
    public Map<String, Object> verifyOtp(String rawEmail, String code) {
        requireConfigured();
        String email = normalize(rawEmail);
        if (!allowedEmails().contains(email)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired login code");
        }
        Otp otp = otpRepository
                .findFirstByEmailIgnoreCaseAndCodeAndOtpTypeAndUsedFalseAndExpiresAtAfterOrderByCreatedAtDesc(
                        email, code == null ? "" : code.trim(), OTP_TYPE, Instant.now())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Invalid or expired login code"));
        otp.setUsed(true);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("email", email);
        result.put("token", jwtService.issueSuperAdminAccessToken(email));
        return result;
    }

    private Set<String> allowedEmails() {
        return Arrays.stream(configuredEmails.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .map(value -> value.toLowerCase(java.util.Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
    }

    private void requireConfigured() {
        if (loginSecret == null || loginSecret.isBlank() || allowedEmails().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Super-admin login is not configured");
        }
    }

    private String normalize(String email) {
        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email is required");
        }
        return email.trim().toLowerCase(java.util.Locale.ROOT);
    }
}
