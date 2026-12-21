package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.LoginResponse;
import com.ellifo.backend.dto.PublicFormSubmissionDto;
import com.ellifo.backend.entity.Otp;
import com.ellifo.backend.repository.OtpRepository;
import com.ellifo.backend.service.AuthService;
import com.ellifo.backend.service.PublicOnlineTestService;
import com.ellifo.backend.service.PublicPortalService;
import java.time.Instant;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/public")
@RequiredArgsConstructor
public class PublicController {
  private final PublicPortalService service;
  private final OtpRepository otpRepository;
  private final AuthService authService;
  private final PublicOnlineTestService onlineTests;

  @GetMapping("/tenant/resolve")
  public ApiResponseDto<?> resolveTenant(@RequestParam String slug) {
    return service.resolveTenant(slug);
  }

  @PostMapping("/direct-login")
  public LoginResponse directLogin(@RequestBody Map<String, Object> request) {
    String code = request.get("code") == null ? "" : request.get("code").toString().trim();
    Otp loginCode =
        otpRepository
            .findFirstByCodeAndOtpTypeAndUsedFalseAndExpiresAtAfterOrderByCreatedAtDesc(
                code, "DIRECT_LOGIN", Instant.now())
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Login link is invalid or has expired. Open it again from the admin"
                            + " panel."));
    loginCode.setUsed(true);
    return authService.impersonatedSession(loginCode.getUser());
  }

  @PostMapping("/contact")
  public ApiResponseDto<?> contact(@RequestBody Map<String, Object> request) {
    return service.submitContact(request);
  }

  @GetMapping("/online-test/{publicToken}")
  public ApiResponseDto<?> getOnlineTest(
      @PathVariable String publicToken, Authentication authentication) {
    return onlineTests.getTest(publicToken, authentication);
  }

  @PostMapping("/online-test/{publicToken}/start")
  public ApiResponseDto<?> startOnlineTest(
      @PathVariable String publicToken,
      @RequestBody(required = false) Map<String, Object> request,
      Authentication authentication) {
    return onlineTests.start(publicToken, request == null ? Map.of() : request, authentication);
  }

  @PostMapping("/online-test/{publicToken}/attempt/{attemptId}/submit")
  public ApiResponseDto<?> submitOnlineTest(
      @PathVariable String publicToken,
      @PathVariable Integer attemptId,
      @RequestBody(required = false) Map<String, Object> request) {
    return onlineTests.submit(publicToken, attemptId, request == null ? Map.of() : request);
  }

  @GetMapping("/enquiry/{publicToken}")
  public ApiResponseDto<?> enquiryForm(@PathVariable String publicToken) {
    return service.form(publicToken, "ENQUIRY_FORM");
  }

  @PostMapping("/enquiry/{publicToken}")
  public ApiResponseDto<?> submitEnquiry(
      @PathVariable String publicToken, @RequestBody PublicFormSubmissionDto body) {
    return service.submitEnquiry(publicToken, body);
  }

  @GetMapping("/admission/{publicToken}")
  public ApiResponseDto<?> admissionForm(@PathVariable String publicToken) {
    return service.form(publicToken, "ADMISSION_FORM");
  }

  @PostMapping("/admission/{publicToken}")
  public ApiResponseDto<?> submitAdmission(
      @PathVariable String publicToken, @RequestBody PublicFormSubmissionDto body) {
    return service.submitAdmission(publicToken, body);
  }
}
