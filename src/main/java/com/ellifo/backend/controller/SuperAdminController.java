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
  private final com.ellifo.backend.service.SuperAdminOperationsService operations;
  private final com.ellifo.backend.service.SuperAdminLogService logs;
  private final com.ellifo.backend.service.MessageTemplateService messageTemplates;
  private final com.ellifo.backend.service.PlatformAdminMessageService messages;
  @org.springframework.beans.factory.annotation.Value("${spring.mail.username:}")
  private String emailFrom;

  @GetMapping("/messages")
  public ApiResponseDto<?> messages(@RequestParam(required = false) String search,
      @RequestParam(required = false) String channel, @RequestParam(required = false) String status,
      @RequestParam(defaultValue = "200") int limit) {
    return messages.history(search, channel, status, limit, null);
  }

  @GetMapping("/contact-enquiries/{id}/messages")
  public ApiResponseDto<?> enquiryMessages(@PathVariable Integer id,
      @RequestParam(defaultValue = "200") int limit) {
    return messages.history(null, null, null, limit, id);
  }

  @PostMapping("/messages/email")
  public ApiResponseDto<?> sendEmail(@Valid @RequestBody PlatformAdminMessageRequestDto body) {
    return messages.send("EMAIL", body);
  }

  @PostMapping("/messages/whatsapp")
  public ApiResponseDto<?> prepareWhatsapp(@Valid @RequestBody PlatformAdminMessageRequestDto body) {
    return messages.send("WHATSAPP", body);
  }

  @GetMapping("/otps")
  public ApiResponseDto<?> otps(@RequestParam(required = false) String search,
      @RequestParam(required = false) String status) {
    return operations.otps(search, status);
  }

  @DeleteMapping("/otps/{id}")
  public ApiResponseDto<?> deleteOtp(@PathVariable Integer id) {
    return operations.deleteOtp(id);
  }

  @GetMapping("/db/tables")
  public ApiResponseDto<?> databaseTables() {
    return operations.databaseTables();
  }

  @GetMapping("/logs/files")
  public ApiResponseDto<?> logFiles() {
    return logs.files();
  }

  @GetMapping("/logs")
  public ApiResponseDto<?> logs(@RequestParam String file, @RequestParam(defaultValue = "200") int limit,
      @RequestParam(required = false) String level, @RequestParam(required = false) String search,
      @RequestParam(required = false) String email, @RequestParam(required = false) String org,
      @RequestParam(required = false) String type) {
    return logs.read(file, limit, level, search, email, org, type);
  }

  @GetMapping("/logs/download")
  public org.springframework.http.ResponseEntity<org.springframework.core.io.Resource> downloadLog(@RequestParam String file) {
    var resource = logs.download(file);
    return org.springframework.http.ResponseEntity.ok()
        .contentType(org.springframework.http.MediaType.TEXT_PLAIN)
        .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
            org.springframework.http.ContentDisposition.attachment().filename(file).build().toString())
        .body(resource);
  }

  @GetMapping("/message-templates")
  public ApiResponseDto<?> messageTemplates(@RequestParam(required = false) String channel) {
    return messageTemplates.listPlatform(channel).withExtra("emailFrom", emailFrom);
  }

  @PostMapping("/message-templates")
  public ApiResponseDto<?> createMessageTemplate(
      @org.springframework.validation.annotation.Validated(MessageTemplateRequestDto.Create.class)
      @RequestBody MessageTemplateRequestDto body) {
    return messageTemplates.createPlatform(body);
  }

  @PutMapping("/message-templates/{id}")
  public ApiResponseDto<?> updateMessageTemplate(@PathVariable Integer id,
      @Valid @RequestBody MessageTemplateRequestDto body) {
    return messageTemplates.updatePlatform(id, body);
  }

  @DeleteMapping("/message-templates/{id}")
  public ApiResponseDto<?> deleteMessageTemplate(@PathVariable Integer id) {
    return messageTemplates.deletePlatform(id);
  }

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
