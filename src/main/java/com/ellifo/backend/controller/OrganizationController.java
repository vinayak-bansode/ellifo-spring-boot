package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.OrganizationUpdateRequestDto;
import com.ellifo.backend.service.CurrentUserService;
import com.ellifo.backend.service.OrganizationAssetStorageService;
import com.ellifo.backend.service.OrganizationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/organizations")
public class OrganizationController extends OrganizationScopedController {
  private final OrganizationService organizationService;
  private final OrganizationAssetStorageService assetStorageService;
  private final String publicBaseUrl;

  public OrganizationController(
      CurrentUserService currentUserService,
      OrganizationService organizationService,
      OrganizationAssetStorageService assetStorageService,
      @Value("${app.public-base-url:http://localhost:3000}") String publicBaseUrl) {
    super(currentUserService);
    this.organizationService = organizationService;
    this.assetStorageService = assetStorageService;
    this.publicBaseUrl = publicBaseUrl;
  }

  @GetMapping("/alllist")
  public ApiResponseDto<?> list(Authentication authentication) {
    return organizationService.listForOrganization(organizationId(authentication));
  }

  @GetMapping("/public-token")
  public ApiResponseDto<?> publicToken(Authentication authentication) {
    return organizationService.publicToken(organizationId(authentication), publicBaseUrl);
  }

  @PostMapping("/regenerate-public-token")
  public ApiResponseDto<?> regeneratePublicToken(Authentication authentication) {
    return organizationService.regeneratePublicToken(organizationId(authentication), publicBaseUrl);
  }

  @GetMapping(value = {"", "/", "/list"}, produces = org.springframework.http.MediaType.APPLICATION_JSON_VALUE)
  public ApiResponseDto<?> getCurrent(Authentication authentication) {
    return organizationService.getCurrent(organizationId(authentication));
  }

  @PostMapping("/update")
  public ApiResponseDto<?> update(
      Authentication authentication, @jakarta.validation.Valid @RequestBody OrganizationUpdateRequestDto request) {
    return organizationService.update(organizationId(authentication), request);
  }

  @PostMapping(value = "/upload-logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ApiResponseDto<?> uploadLogo(
      Authentication authentication, @RequestParam("file") MultipartFile file) {
    return organizationService.uploadAsset(organizationId(authentication), "logo", file);
  }

  @PostMapping(value = "/upload-stamp", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ApiResponseDto<?> uploadStamp(
      Authentication authentication, @RequestParam("file") MultipartFile file) {
    return organizationService.uploadAsset(organizationId(authentication), "stamp", file);
  }

  @GetMapping("/assets/{type}/{filename}")
  public ResponseEntity<Resource> asset(
      Authentication authentication, @PathVariable String type, @PathVariable String filename) {
    if (!"logo".equals(type) && !"stamp".equals(type))
      throw new org.springframework.web.server.ResponseStatusException(
          org.springframework.http.HttpStatus.NOT_FOUND, "Organization asset not found");
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(assetStorageService.contentType(filename)))
        .body(assetStorageService.load(organizationId(authentication), type, filename));
  }
}
