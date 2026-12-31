package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.UserProfileResponse;
import com.ellifo.backend.dto.UserListItemResponseDto;
import com.ellifo.backend.dto.UserResponseDto;
import com.ellifo.backend.dto.UserUpsertRequestDto;
import com.ellifo.backend.dto.UserPermissionsRequestDto;
import com.ellifo.backend.dto.FcmTokenRequestDto;
import com.ellifo.backend.dto.IdResponseDto;
import com.ellifo.backend.dto.PermissionEntityResponseDto;
import com.ellifo.backend.dto.UrlResponseDto;
import com.ellifo.backend.dto.UserIdResponseDto;
import com.ellifo.backend.security.RequiresAnyPermission;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.CurrentUserService;
import com.ellifo.backend.service.UserService;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/users")
public class UserController extends OrganizationScopedController {
  private final UserService userService;
  private final com.ellifo.backend.service.SignatureStorageService signatureStorageService;

  public UserController(
      CurrentUserService currentUserService,
      UserService userService,
      com.ellifo.backend.service.SignatureStorageService signatureStorageService) {
    super(currentUserService);
    this.userService = userService;
    this.signatureStorageService = signatureStorageService;
  }

  @GetMapping(value = {"", "/", "/list"}, produces = org.springframework.http.MediaType.APPLICATION_JSON_VALUE)
  public ApiResponseDto<List<UserListItemResponseDto>> list(Authentication authentication) {
    return userService.listByOrganization(organizationId(authentication));
  }

  @GetMapping({"/{id}", "/get/{id}"})
  public ApiResponseDto<UserResponseDto> get(Authentication authentication, @PathVariable Integer id) {
    return userService.getById(id, organizationId(authentication));
  }

  @GetMapping({"/email/{email}", "/get-by-email/{email}"})
  public ApiResponseDto<UserResponseDto> byEmail(Authentication authentication, @PathVariable String email) {
    return userService.getByEmail(email, organizationId(authentication));
  }

  @PostMapping({"", "/", "/create"})
  @RequiresAnyPermission({"ADD_USER", "EDIT_USER", "ADD_TEACHER", "EDIT_TEACHER"})
  public ApiResponseDto<UserResponseDto> create(
      Authentication authentication, @jakarta.validation.Valid @RequestBody UserUpsertRequestDto request) {
    return userService.createOrUpdate(request, organizationId(authentication));
  }

  @RequestMapping(value = "/update", method = {RequestMethod.POST, RequestMethod.PUT})
  @RequiresAnyPermission({"EDIT_USER", "EDIT_TEACHER"})
  public ApiResponseDto<UserResponseDto> update(
      Authentication authentication, @jakarta.validation.Valid @RequestBody UserUpsertRequestDto request) {
    if (request.getId() == null) {
      throw new org.springframework.web.server.ResponseStatusException(
          org.springframework.http.HttpStatus.BAD_REQUEST, "User id is required for update.");
    }
    return userService.createOrUpdate(request, organizationId(authentication));
  }

  @DeleteMapping("/delete")
  @RequiresPermission("DELETE_USER")
  public ApiResponseDto<IdResponseDto> delete(Authentication authentication, @RequestParam Integer id) {
    return userService.delete(id, organizationId(authentication));
  }

  @PutMapping("/fcm-token")
  public ApiResponseDto<UserIdResponseDto> updateFcmToken(
      Authentication authentication, @jakarta.validation.Valid @RequestBody FcmTokenRequestDto request) {
    return userService.updateFcmToken(Integer.valueOf(authentication.getName()), request);
  }

  @GetMapping("/permissions/structure")
  @RequiresRole("ADMIN")
  public ApiResponseDto<List<PermissionEntityResponseDto>> permissionStructure(Authentication authentication) {
    return userService.permissionStructure(organizationId(authentication));
  }

  @GetMapping("/permissions/role/{role}")
  @RequiresRole("ADMIN")
  public ApiResponseDto<List<PermissionEntityResponseDto>> rolePermissions(
      Authentication authentication, @PathVariable String role) {
    return userService.rolePermissions(role, organizationId(authentication));
  }

  @PostMapping("/permissions/role/{role}/reset")
  @RequiresRole("ADMIN")
  public ApiResponseDto<List<PermissionEntityResponseDto>> resetRolePermissions(
      Authentication authentication, @PathVariable String role) {
    return userService.resetRolePermissions(role, organizationId(authentication));
  }

  @GetMapping("/{id}/permissions")
  @RequiresRole("ADMIN")
  public ApiResponseDto<List<PermissionEntityResponseDto>> userPermissions(
      Authentication authentication, @PathVariable Integer id) {
    return userService.userPermissions(id, organizationId(authentication));
  }

  @PutMapping("/{id}/permissions/reset")
  @RequiresRole("ADMIN")
  public ApiResponseDto<List<PermissionEntityResponseDto>> resetUserPermissions(
      Authentication authentication, @PathVariable Integer id) {
    return userService.resetUserPermissions(id, organizationId(authentication));
  }

  @PutMapping("/permissions")
  @RequiresRole("ADMIN")
  public ApiResponseDto<List<PermissionEntityResponseDto>> updatePermissions(
      Authentication authentication, @jakarta.validation.Valid @RequestBody UserPermissionsRequestDto request) {
    return userService.updatePermissions(request, organizationId(authentication));
  }

  @PostMapping(value = "/upload-signature", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ApiResponseDto<UrlResponseDto> uploadSignature(
      Authentication authentication,
      @RequestParam("file") MultipartFile file,
      @RequestParam(required = false) Integer userId) {
    Integer actorId = Integer.valueOf(authentication.getName());
    return userService.uploadSignature(
        userId == null ? actorId : userId, organizationId(authentication), file);
  }

  @GetMapping("/signature/{userId}/{filename}")
  public ResponseEntity<Resource> signature(
      Authentication authentication, @PathVariable Integer userId, @PathVariable String filename) {
    Integer organizationId = organizationId(authentication);
    userService.requireInOrganization(userId, organizationId);
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(signatureStorageService.contentType(filename)))
        .body(signatureStorageService.load(organizationId, userId, filename));
  }

  @GetMapping("/me")
  public UserProfileResponse profile(Authentication authentication) {
    return userService.getProfile(Integer.valueOf(authentication.getName()));
  }
}
