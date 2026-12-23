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
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(authService.login(request));
  }

  @PostMapping("/signinwithgoogle")
  public ResponseEntity<LoginResponse> signInWithGoogle(@jakarta.validation.Valid @RequestBody GoogleLoginRequest request) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(authService.googleLogin(request));
  }

  @PostMapping("/refresh-token")
  public ResponseEntity<LoginResponse> refreshToken(@Valid @RequestBody RefreshRequest request) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(authService.refresh(request.refreshToken()));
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
}
