package com.ellifo.backend.controller;

import com.ellifo.backend.dto.GoogleLoginRequest;
import com.ellifo.backend.dto.LoginRequest;
import com.ellifo.backend.dto.LoginResponse;
import com.ellifo.backend.dto.OtpRequest;
import com.ellifo.backend.dto.RefreshRequest;
import com.ellifo.backend.dto.RegisterRequest;
import com.ellifo.backend.dto.RegisterResponse;
import com.ellifo.backend.dto.ChangePasswordRequest;
import com.ellifo.backend.service.AuthService;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {
  private final AuthService authService;

  @GetMapping("/health")
  public java.util.Map<String, String> health() {
    return java.util.Map.of("status", "UP");
  }

  @PostMapping("/login")
  public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
    return loginResponse(authService.login(request));
  }

  @PostMapping("/signinwithgoogle")
  public ResponseEntity<LoginResponse> signInWithGoogle(@jakarta.validation.Valid @RequestBody GoogleLoginRequest request) {
    LoginResponse response = authService.googleLogin(request);
    return loginResponse(response);
  }

  @PostMapping("/refresh-token")
  public ResponseEntity<LoginResponse> refreshToken(@RequestBody JsonNode request) {
    LoginResponse response = authService.refresh(extractRefreshToken(request));
    return loginResponse(response);
  }

  @PostMapping("/change-password")
  public ResponseEntity<?> changePassword(
      org.springframework.security.core.Authentication authentication,
      @RequestBody ChangePasswordRequest request) {
    return ResponseEntity.ok().cacheControl(CacheControl.noStore())
        .body(authService.changePassword(Integer.valueOf(authentication.getName()), request));
  }

  @PostMapping("/send-otp")
  public ResponseEntity<?> sendPasswordOtp(@Valid @RequestBody OtpRequest request) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(authService.sendOtp(request));
  }

  @PostMapping("/verify-otp")
  public ResponseEntity<?> verifyOtp(@Valid @RequestBody OtpRequest request) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(authService.verifyPasswordOtp(request));
  }

  @PostMapping("/reset-password")
  public ResponseEntity<?> resetPassword(@Valid @RequestBody OtpRequest request) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(authService.resetPassword(request));
  }

  @PostMapping("/register")
  public ResponseEntity<RegisterResponse> register(@Valid @RequestBody RegisterRequest request) {
    return ResponseEntity.status(201)
        .cacheControl(CacheControl.noStore())
        .body(authService.register(request));
  }

  private ResponseEntity<LoginResponse> loginResponse(LoginResponse response) {
    ResponseEntity.BodyBuilder builder = response.success()
        ? ResponseEntity.ok()
        : ResponseEntity.status(
            response.requiresOrganizationSelection()
                ? org.springframework.http.HttpStatus.OK
                : org.springframework.http.HttpStatus.UNAUTHORIZED);
    return builder.cacheControl(CacheControl.noStore()).body(response);
  }

  private String extractRefreshToken(JsonNode request) {
    if (request != null && request.isTextual()) {
      String token = request.asText().trim();
      if (!token.isEmpty()) return token;
    } else if (request != null && request.isObject()) {
      for (String field : new String[] {"refreshToken", "token", "refresh_token"}) {
        JsonNode value = request.get(field);
        if (value != null && value.isTextual() && !value.asText().isBlank()) {
          return value.asText().trim();
        }
      }
    }
    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "refreshToken is required");
  }
}
