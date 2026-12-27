package com.ellifo.backend.controller;

import com.ellifo.backend.dto.*;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.SuperAdminManagementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/super-admin")
@RequiredArgsConstructor
public class SuperAdminController {
  private final SuperAdminManagementService service;

  @GetMapping({ "/panel", "/panel/" })
  @RequiresRole("SUPER_ADMIN")
  public String panel() {
    return service.panel();
  }

  @PostMapping("/login/request-otp")
  public SuperAdminOtpRequestedResponseDto requestLoginOtp(
      @Valid @RequestBody SuperAdminManagementService.LoginOtpRequest body) {
    return service.requestLoginOtp(body);
  }

  @PostMapping("/login/verify-otp")
  public SuperAdminOtpVerifiedResponseDto verifyLoginOtp(
      @Valid @RequestBody SuperAdminManagementService.VerifyOtpRequest body) {
    return service.verifyLoginOtp(body);
  }

  @GetMapping("/stats")
  @RequiresRole("SUPER_ADMIN")
  public ApiResponseDto<?> stats() {
    return service.stats();
  }

  @GetMapping("/organizations")
  @RequiresRole("SUPER_ADMIN")
  public ApiResponseDto<?> organizations(@RequestParam(required = false) String search) {
    return service.organizations(search);
  }

  @GetMapping("/organizations/{id}/usage")
  @RequiresRole("SUPER_ADMIN")
  public ApiResponseDto<?> usage(@PathVariable Integer id) {
    return service.usage(id);
  }

  @PatchMapping("/organizations/{id}/toggle-status")
  @RequiresRole("SUPER_ADMIN")
  public ApiResponseDto<?> toggleStatus(@PathVariable Integer id) {
    return service.toggleStatus(id);
  }

  @DeleteMapping("/organizations/{id}")
  @RequiresRole("SUPER_ADMIN")
  public ApiResponseDto<?> deleteOrganization(@PathVariable Integer id) {
    return service.deleteOrganization(id);
  }

  @PostMapping("/organizations/{id}/extend-expiry")
  @RequiresRole("SUPER_ADMIN")
  public ApiResponseDto<?> extendExpiry(@PathVariable Integer id, @jakarta.validation.Valid @RequestBody SuperAdminExpiryRequestDto body) {
    return service.extendExpiry(id, body);
  }

  @PatchMapping("/organizations/{id}/subscription")
  @RequiresRole("SUPER_ADMIN")
  public ApiResponseDto<?> updateSubscription(@PathVariable Integer id,
      @jakarta.validation.Valid @RequestBody SuperAdminSubscriptionRequestDto body) {
    return service.updateSubscription(id, body);
  }

  @PostMapping("/organizations/{id}/reset-role-permissions")
  @RequiresRole("SUPER_ADMIN")
  public ApiResponseDto<?> resetRolePermissions(@PathVariable Integer id,
      @jakarta.validation.Valid @RequestBody SuperAdminRoleResetRequestDto body) {
    return service.resetRolePermissions(id, body);
  }

  @GetMapping("/organizations/{id}/features")
  @RequiresRole("SUPER_ADMIN")
  public ApiResponseDto<?> features(@PathVariable Integer id) {
    return service.features(id);
  }

  @PutMapping("/organizations/{id}/features")
  @RequiresRole("SUPER_ADMIN")
  public ApiResponseDto<?> updateFeatures(@PathVariable Integer id, @jakarta.validation.Valid @RequestBody SuperAdminFeaturesRequestDto body) {
    return service.updateFeatures(id, body);
  }

  @GetMapping("/features")
  @RequiresRole("SUPER_ADMIN")
  public ApiResponseDto<?> featureCatalog() {
    return service.featureCatalog();
  }

  @PutMapping("/features/defaults")
  @RequiresRole("SUPER_ADMIN")
  public ApiResponseDto<?> updateFeatureDefaults(@jakarta.validation.Valid @RequestBody SuperAdminFeatureDefaultsRequestDto body) {
    return service.updateFeatureDefaults(body);
  }

  @PostMapping({ "/organizations/{id}/impersonate", "/organizations/{id}/login" })
  @RequiresRole("SUPER_ADMIN")
  public ApiResponseDto<?> impersonate(@PathVariable Integer id) {
    return service.impersonate(id);
  }
}
