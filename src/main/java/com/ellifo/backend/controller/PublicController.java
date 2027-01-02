package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.LoginResponse;
import com.ellifo.backend.dto.LoginCodeRequestDto;
import com.ellifo.backend.dto.ContactEnquiryRequestDto;
import com.ellifo.backend.dto.OnlineTestStartRequestDto;
import com.ellifo.backend.dto.OnlineTestSubmissionRequestDto;
import com.ellifo.backend.dto.PublicFormSubmissionDto;
import com.ellifo.backend.service.AuthService;
import com.ellifo.backend.service.PublicOnlineTestService;
import com.ellifo.backend.service.PublicPortalService;
import com.ellifo.backend.service.PublicDocumentVerificationService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/public")
@RequiredArgsConstructor
public class PublicController {
  private final PublicPortalService service;
  private final AuthService authService;
  private final PublicOnlineTestService onlineTests;
  private final PublicDocumentVerificationService verificationService;

  @GetMapping("/school/{publicToken}/logo")
  public org.springframework.http.ResponseEntity<org.springframework.core.io.Resource> schoolLogo(
      @PathVariable String publicToken) {
    var logo = service.publicLogo(publicToken);
    return org.springframework.http.ResponseEntity.ok()
        .contentType(org.springframework.http.MediaTypeFactory.getMediaType(logo)
            .orElse(MediaType.APPLICATION_OCTET_STREAM))
        .body(logo);
  }

  @GetMapping("/tenant/resolve")
  public ApiResponseDto<?> resolveTenant(@RequestParam String slug) {
    return service.resolveTenant(slug);
  }

  @PostMapping("/direct-login")
  public LoginResponse directLogin(@jakarta.validation.Valid @RequestBody LoginCodeRequestDto request) {
    return authService.exchangeDirectLoginCode(request.code());
  }

  @GetMapping(value = "/verify/{token}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ApiResponseDto<?> verify(@PathVariable String token) {
    return ApiResponseDto.success(verificationService.verify(token));
  }

  @PostMapping("/contact")
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponseDto<?> contact(@jakarta.validation.Valid @RequestBody ContactEnquiryRequestDto request) {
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
      @jakarta.validation.Valid @RequestBody(required = false) OnlineTestStartRequestDto request,
      Authentication authentication) {
    return onlineTests.start(publicToken, request, authentication);
  }

  @PostMapping("/online-test/{publicToken}/attempt/{attemptId}/submit")
  public ApiResponseDto<?> submitOnlineTest(
      @PathVariable String publicToken,
      @PathVariable Integer attemptId,
      @jakarta.validation.Valid @RequestBody(required = false) OnlineTestSubmissionRequestDto request) {
    return onlineTests.submit(publicToken, attemptId, request);
  }

  @GetMapping("/enquiry/{publicToken}")
  public ApiResponseDto<?> enquiryForm(@PathVariable String publicToken) {
    return service.form(publicToken, "ENQUIRY_FORM");
  }

  @PostMapping("/enquiry/{publicToken}")
  public ApiResponseDto<?> submitEnquiry(
      @PathVariable String publicToken, @jakarta.validation.Valid @RequestBody PublicFormSubmissionDto body) {
    return service.submitEnquiry(publicToken, body);
  }

  @GetMapping("/admission/{publicToken}")
  public ApiResponseDto<?> admissionForm(@PathVariable String publicToken) {
    return service.form(publicToken, "ADMISSION_FORM");
  }

  @PostMapping("/admission/{publicToken}")
  public ApiResponseDto<?> submitAdmission(
      @PathVariable String publicToken, @jakarta.validation.Valid @RequestBody PublicFormSubmissionDto body) {
    return service.submitAdmission(publicToken, body);
  }
}
