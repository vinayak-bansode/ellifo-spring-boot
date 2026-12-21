package com.ellifo.backend.controller;

import com.ellifo.backend.dto.UsersResponseDto;
import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.service.CurrentUserService;
import com.ellifo.backend.service.UserService;
import com.ellifo.backend.dto.UserProfileResponse;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.security.RequiresAnyPermission;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.RequestMapping;

@RestController
@RequestMapping("/users")
public class UserController extends OrganizationScopedController {
    private final UserService userService;
    private final com.ellifo.backend.service.SignatureStorageService signatureStorageService;

    public UserController(CurrentUserService currentUserService, UserService userService,
            com.ellifo.backend.service.SignatureStorageService signatureStorageService) {
        super(currentUserService);
        this.userService = userService;
        this.signatureStorageService = signatureStorageService;
    }

    @GetMapping
    public ApiResponseDto<?> list(Authentication authentication) {
        return userService.listByOrganization(organizationId(authentication));
    }

    @GetMapping("/{id}")
    public ApiResponseDto<?> get(Authentication authentication, @PathVariable Integer id) {
        return userService.getById(id, organizationId(authentication));
    }

    @GetMapping("/email/{email}")
    public ApiResponseDto<?> byEmail(Authentication authentication, @PathVariable String email) {
        return userService.getByEmail(email, organizationId(authentication));
    }

    @PostMapping
    @RequiresAnyPermission({"ADD_USER", "EDIT_USER", "ADD_TEACHER", "EDIT_TEACHER"})
    public ApiResponseDto<?> create(Authentication authentication, @RequestBody Map<String, Object> request) {
        return userService.createOrUpdate(request, organizationId(authentication));
    }

    @DeleteMapping("/delete")
    @RequiresPermission("DELETE_USER")
    public ApiResponseDto<?> delete(Authentication authentication, @RequestParam Integer id) {
        return userService.delete(id, organizationId(authentication));
    }

    @PutMapping("/fcm-token")
    public ApiResponseDto<?> updateFcmToken(Authentication authentication,
            @RequestBody Map<String, Object> request) {
        return userService.updateFcmToken(Integer.valueOf(authentication.getName()), request);
    }

    @GetMapping("/permissions/structure")
    @RequiresRole("ADMIN")
    public ApiResponseDto<?> permissionStructure(Authentication authentication) {
        return userService.permissionStructure(organizationId(authentication));
    }

    @GetMapping("/permissions/role/{role}")
    @RequiresRole("ADMIN")
    public ApiResponseDto<?> rolePermissions(Authentication authentication, @PathVariable String role) {
        return userService.rolePermissions(role, organizationId(authentication));
    }

    @PostMapping("/permissions/role/{role}/reset")
    @RequiresRole("ADMIN")
    public ApiResponseDto<?> resetRolePermissions(Authentication authentication, @PathVariable String role) {
        return userService.resetRolePermissions(role, organizationId(authentication));
    }

    @GetMapping("/{id}/permissions")
    @RequiresRole("ADMIN")
    public ApiResponseDto<?> userPermissions(Authentication authentication, @PathVariable Integer id) {
        return userService.userPermissions(id, organizationId(authentication));
    }

    @PutMapping("/{id}/permissions/reset")
    @RequiresRole("ADMIN")
    public ApiResponseDto<?> resetUserPermissions(Authentication authentication, @PathVariable Integer id) {
        return userService.resetUserPermissions(id, organizationId(authentication));
    }

    @PutMapping("/permissions")
    @RequiresRole("ADMIN")
    public ApiResponseDto<?> updatePermissions(Authentication authentication,
            @RequestBody Map<String, Object> request) {
        return userService.updatePermissions(request, organizationId(authentication));
    }

    @PostMapping(value = "/upload-signature", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponseDto<?> uploadSignature(Authentication authentication,
            @RequestParam("file") MultipartFile file, @RequestParam(required = false) Integer userId) {
        Integer actorId = Integer.valueOf(authentication.getName());
        return userService.uploadSignature(userId == null ? actorId : userId,
                organizationId(authentication), file);
    }

    @GetMapping("/signature/{userId}/{filename}")
    public ResponseEntity<Resource> signature(Authentication authentication,
            @PathVariable Integer userId, @PathVariable String filename) {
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
