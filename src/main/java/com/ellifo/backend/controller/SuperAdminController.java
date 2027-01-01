package com.ellifo.backend.controller;

import com.ellifo.backend.dto.*;
import com.ellifo.backend.security.RequiresPlatformAdmin;
import com.ellifo.backend.service.SuperAdminManagementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiresPlatformAdmin
@RequestMapping("/super-admin")
@RequiredArgsConstructor
public class SuperAdminController {
  private final SuperAdminManagementService service;
  private final com.ellifo.backend.service.SuperAdminPanelService panelService;

  @GetMapping("/stats")
  public ApiResponseDto<?> stats() {
    return service.stats();
  }

  @GetMapping("/organizations")
  public ApiResponseDto<?> organizations(@RequestParam(required = false) String search) {
    return service.organizations(search);
  }

  @GetMapping("/organizations/{id}/usage")
  public ApiResponseDto<?> usage(@PathVariable Integer id) {
    return service.usage(id);
  }

  @PatchMapping("/organizations/{id}/toggle-status")
  public ApiResponseDto<?> toggleStatus(@PathVariable Integer id) {
    return service.toggleStatus(id);
  }

  @DeleteMapping("/organizations/{id}")
  public ApiResponseDto<?> deleteOrganization(@PathVariable Integer id) {
    return service.deleteOrganization(id);
  }

  @PostMapping("/organizations/{id}/extend-expiry")
  public ApiResponseDto<?> extendExpiry(@PathVariable Integer id, @jakarta.validation.Valid @RequestBody SuperAdminExpiryRequestDto body) {
    return service.extendExpiry(id, body);
  }

  @PatchMapping("/organizations/{id}/subscription")
  public ApiResponseDto<?> updateSubscription(@PathVariable Integer id,
      @jakarta.validation.Valid @RequestBody SuperAdminSubscriptionRequestDto body) {
    return service.updateSubscription(id, body);
  }

  @PostMapping("/organizations/{id}/reset-role-permissions")
  public ApiResponseDto<?> resetRolePermissions(@PathVariable Integer id,
      @jakarta.validation.Valid @RequestBody SuperAdminRoleResetRequestDto body) {
    return service.resetRolePermissions(id, body);
  }

  @GetMapping("/organizations/{id}/features")
  public ApiResponseDto<?> features(@PathVariable Integer id) {
    return service.features(id);
  }

  @PutMapping("/organizations/{id}/features")
  public ApiResponseDto<?> updateFeatures(@PathVariable Integer id, @jakarta.validation.Valid @RequestBody SuperAdminFeaturesRequestDto body) {
    return service.updateFeatures(id, body);
  }

  @GetMapping("/features")
  public ApiResponseDto<?> featureCatalog() {
    return service.featureCatalog();
  }

  @PutMapping("/features/defaults")
  public ApiResponseDto<?> updateFeatureDefaults(@jakarta.validation.Valid @RequestBody SuperAdminFeatureDefaultsRequestDto body) {
    return service.updateFeatureDefaults(body);
  }

  @PostMapping({ "/organizations/{id}/impersonate", "/organizations/{id}/login" })
  public ApiResponseDto<?> impersonate(@PathVariable Integer id) {
    return service.impersonate(id);
  }

  @GetMapping("/contact-enquiries")
  public ApiResponseDto<?> contactEnquiries(
      @RequestParam(required = false) String search,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String source) {
    return panelService.contactEnquiries(search, status, source);
  }

  @PostMapping("/contact-enquiries")
  public ApiResponseDto<?> createContactEnquiry(@RequestBody java.util.Map<String, Object> body) {
    return panelService.saveContactEnquiry(null, body);
  }

  @PutMapping("/contact-enquiries/{id}")
  public ApiResponseDto<?> updateContactEnquiry(
      @PathVariable Integer id, @RequestBody java.util.Map<String, Object> body) {
    return panelService.saveContactEnquiry(id, body);
  }

  @PatchMapping("/contact-enquiries/{id}/status")
  public ApiResponseDto<?> updateContactEnquiryStatus(
      @PathVariable Integer id, @RequestBody java.util.Map<String, Object> body) {
    return panelService.updateContactEnquiryStatus(id, body);
  }

  @DeleteMapping("/contact-enquiries/{id}")
  public ApiResponseDto<?> deleteContactEnquiry(@PathVariable Integer id) {
    return panelService.deleteContactEnquiry(id);
  }

  @GetMapping("/templates/options")
  public ApiResponseDto<?> templateOptions() {
    return panelService.templateOptions();
  }

  @GetMapping("/templates")
  public ApiResponseDto<?> templates(
      @RequestParam(required = false) String search,
      @RequestParam(required = false) String type,
      @RequestParam(required = false) String organization) {
    return panelService.templates(search, type, organization);
  }

  @PostMapping("/templates")
  public ApiResponseDto<?> createTemplate(@RequestBody java.util.Map<String, Object> body) {
    return panelService.saveTemplate(null, body);
  }

  @PutMapping("/templates/{id}")
  public ApiResponseDto<?> updateTemplate(
      @PathVariable Integer id, @RequestBody java.util.Map<String, Object> body) {
    return panelService.saveTemplate(id, body);
  }

  @DeleteMapping("/templates/{id}")
  public ApiResponseDto<?> deleteTemplate(@PathVariable Integer id) {
    return panelService.deleteTemplate(id);
  }

  @GetMapping("/templates/preview")
  public ApiResponseDto<?> previewTemplate(
      @RequestParam String type, @RequestParam String file) {
    return panelService.previewTemplate(type, file);
  }
}
