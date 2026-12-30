package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.UserListItemResponseDto;
import com.ellifo.backend.dto.UserResponseDto;
import com.ellifo.backend.dto.IdResponseDto;
import com.ellifo.backend.dto.UserIdResponseDto;
import com.ellifo.backend.dto.UrlResponseDto;
import com.ellifo.backend.dto.PermissionEntityResponseDto;
import com.ellifo.backend.dto.UserUpsertRequestDto;
import com.ellifo.backend.dto.UserPermissionsRequestDto;
import com.ellifo.backend.dto.FcmTokenRequestDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ellifo.backend.dto.UserProfileResponse;
import com.ellifo.backend.exception.ApiContractException;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.OrganizationConfiguration;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.OrganizationConfigurationRepository;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.repository.UserRepository;
import jakarta.persistence.EntityManager;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class UserService {
  private static final List<PermissionEntity> PERMISSION_ENTITIES = List.of(
      new PermissionEntity("STUDENT_MAPPING", "Student Mapping"),
      new PermissionEntity("TEACHER_ASSIGNMENT", "Teacher Assignment"),
      new PermissionEntity("ACADEMIC_YEAR", "Academic Year"),
      new PermissionEntity("EXAM_RESULT", "Exam Result"),
      new PermissionEntity("ONLINE_TEST", "Online Test"),
      new PermissionEntity("DOC_TEMPLATE", "Doc Template"),
      new PermissionEntity("ORG_CONFIG", "Organization Configuration"),
      new PermissionEntity("STUDY_MATERIAL", "Study Material"),
      new PermissionEntity("TEACHER_LEAVE", "Teacher Leave"),
      new PermissionEntity("LESSON_PLAN", "Lesson Plan"),
      new PermissionEntity("TRANSPORT", "Transport"),
      new PermissionEntity("MIGRATION", "Migration"),
      new PermissionEntity("TIMETABLE", "Timetable"),
      new PermissionEntity("ATTENDANCE", "Attendance"),
      new PermissionEntity("ORGANIZATION", "Organization"),
      new PermissionEntity("STANDARD", "Standard"),
      new PermissionEntity("STUDENT", "Student"),
      new PermissionEntity("TEACHER", "Teacher"),
      new PermissionEntity("SUBJECT", "Subject"),
      new PermissionEntity("HOMEWORK", "Homework"),
      new PermissionEntity("ADMISSION", "Admission"),
      new PermissionEntity("ENQUIRY", "Enquiry"),
      new PermissionEntity("NOTIFICATION", "Notification"),
      new PermissionEntity("DOCUMENT", "Document"),
      new PermissionEntity("DASHBOARD", "Dashboard"),
      new PermissionEntity("SKILL", "Skill"),
      new PermissionEntity("SYLLABUS", "Syllabus"),
      new PermissionEntity("EVENT", "Academic Planner"),
      new PermissionEntity("EXAM", "Exam"),
      new PermissionEntity("FEE", "Fee"),
      new PermissionEntity("PDF", "PDF Generation"));

  private final UserRepository userRepository;
  private final OrganizationService organizationService;
  private final CurrentUserService currentUserService;
  private final PasswordEncoder passwordEncoder;
  private final SignatureStorageService signatureStorageService;
  private final ObjectMapper objectMapper;
  private final OrganizationConfigurationRepository configurationRepository;
  private final RolePermissionDefaults rolePermissionDefaults;
  private final OrganizationRepository organizationRepository;
  private final EntityManager entityManager;
  private final StaffHistoryService staffHistoryService;

  @Transactional
  public User getOrCreateHiddenSuperAdmin(Integer organizationId) {
    User existing =
        userRepository.findAllByOrganization_Id(organizationId).stream()
            .filter(user -> "SUPER_ADMIN".equalsIgnoreCase(user.getUserType()))
            .findFirst()
            .orElse(null);
    List<Object> permissions = new ArrayList<>(rolePermissionDefaults.forRole("ADMIN"));
    if (existing != null) {
      existing.setRole("ADMIN");
      existing.setActive(true);
      existing.setMustChangePassword(false);
      existing.setPermissions(permissions);
      return userRepository.save(existing);
    }

    Organization organization =
        organizationRepository
            .findById(organizationId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found"));
    User hidden = new User();
    hidden.setFirstName("Super");
    hidden.setLastName("Admin");
    hidden.setEmail("superadmin@ellifo.internal");
    hidden.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
    hidden.setUserType("SUPER_ADMIN");
    hidden.setRole("ADMIN");
    hidden.setOrganization(organization);
    hidden.setPermissions(permissions);
    hidden.setVerified(true);
    hidden.setActive(true);
    return userRepository.save(hidden);
  }

  public User requireInOrganization(Integer userId, Integer organizationId) {
    return userRepository
        .findByIdAndOrganization_Id(userId, organizationId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Teacher not found"));
  }

  /** Returns a lazy user reference without selecting the user row. */
  public User reference(Integer userId) {
    return userRepository.getReferenceById(userId);
  }

  public boolean canAccess(User user) {
    return user.isActive()
        && (user.getOrganization() == null
            || organizationService.findActive(user.getOrganization().getId()).isPresent());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<UserResponseDto> getById(Integer id, Integer organizationId) {
    User user = requireInOrganization(id, organizationId);
    UserResponseDto response = userResponse(user);
    return ApiResponseDto.success("User retrieved successfully", response)
        .withExtra("user", response);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<UserResponseDto> getByEmail(String email, Integer organizationId) {
    User user =
        userRepository.findAllByOrganization_IdAndEmailIgnoreCase(organizationId, email).stream()
            .findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    UserResponseDto response = userResponse(user);
    return ApiResponseDto.success("User retrieved successfully", response)
        .withExtra("user", response);
  }

  @Transactional
  public ApiResponseDto<UserResponseDto> createOrUpdate(
      UserUpsertRequestDto input, Integer organizationId) {
    String firstName = input.getFirstName();
    String lastName = input.getLastName();
    String email = input.getEmail();
    Integer id = input.getId();
    User user = id == null ? new User() : requireInOrganization(id, organizationId);
    if (userRepository.findAllByOrganization_IdAndEmailIgnoreCase(organizationId, email).stream()
        .anyMatch(existing -> !existing.getId().equals(user.getId()))) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Email is already used in this organization");
    }
    if (id == null) {
      user.setOrganization(entityManager.getReference(Organization.class, organizationId));
      String password = java.util.Objects.toString(input.getPassword(), null);
      user.setPassword(
          passwordEncoder.encode(password == null ? UUID.randomUUID().toString() : password));
      user.setMustChangePassword(true);
    }
    user.setFirstName(firstName);
    user.setLastName(lastName);
    user.setEmail(email.toLowerCase(Locale.ROOT));
    String phone = java.util.Objects.toString(input.getPhone(), null);
    user.setPhone(phone);
    String role = java.util.Objects.toString(input.getRole(), null);
    if (role != null) user.setRole(role.toUpperCase(Locale.ROOT));
    if (input.getActive() != null) user.setActive(input.getActive());
    if (input.getPermissions() != null && input.getPermissions().isArray())
      user.setPermissions(objectMapper.convertValue(input.getPermissions(), List.class));
    else if (id == null) user.setPermissions(roleDefaults(user.getRole(), organizationId));
    User saved = userRepository.save(user);
    UserResponseDto response = userResponse(saved);
    ApiResponseDto<UserResponseDto> result =
        ApiResponseDto.success(
            id == null ? "User created successfully" : "User updated successfully", response);
    return id == null ? result.withExtra("user", response) : result;
  }

  @Transactional
  public ApiResponseDto<IdResponseDto> delete(Integer id, Integer organizationId) {
    User user = requireInOrganization(id, organizationId);
    if (currentUserService.userId().equals(id))
      throw new ApiContractException(HttpStatus.BAD_REQUEST, null, "You cannot delete yourself", Map.of());
    if ("ADMIN".equalsIgnoreCase(user.getRole()))
      throw new ApiContractException(HttpStatus.BAD_REQUEST, null, "An admin cannot be deleted", Map.of());
    List<Map<String, Object>> blockers = staffHistoryService.blockers(id);
    if (!blockers.isEmpty())
      throw new ApiContractException(
          HttpStatus.CONFLICT,
          "HAS_HISTORY",
          user.getFirstName() + " has records in the school and cannot be deleted. Exit the teacher instead to keep the records.",
          Map.of("blockers", blockers));
    userRepository.delete(user);
    return ApiResponseDto.success("User deleted successfully", new IdResponseDto(id));
  }

  @Transactional
  public ApiResponseDto<UserIdResponseDto> updateFcmToken(
      Integer userId, FcmTokenRequestDto request) {
    String token = request.getFcmToken();
    Integer organizationId = currentUserService.organizationId();
    User user = requireInOrganization(userId, organizationId);
    List<User> duplicateTokenOwners = userRepository
        .findAllByOrganization_IdAndFcmToken(organizationId, token).stream()
        .filter(other -> !other.getId().equals(userId) && token.equals(other.getFcmToken()))
        .toList();
    duplicateTokenOwners.forEach(other -> other.setFcmToken(null));
    if (!duplicateTokenOwners.isEmpty()) userRepository.saveAll(duplicateTokenOwners);
    user.setFcmToken(token);
    userRepository.save(user);
    return ApiResponseDto.success("FCM token updated successfully", new UserIdResponseDto(userId));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<PermissionEntityResponseDto>> permissionStructure(Integer organizationId) {
    List<PermissionEntityResponseDto> structure = structured(rolePermissionDefaults.catalog(), List.of());
    return ApiResponseDto.success("Permission structure retrieved successfully", structure)
        .withExtra("structure", structure);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<PermissionEntityResponseDto>> rolePermissions(
      String role, Integer organizationId) {
    String normalized = normalizeRole(role);
    List<Object> permissions = roleDefaults(normalized, organizationId);
    return ApiResponseDto.success(
            "Role permissions retrieved successfully",
            structured(rolePermissionDefaults.catalog(), permissions))
        .withExtra("permissions", structured(rolePermissionDefaults.catalog(), permissions))
        .withExtra("role", normalized);
  }

  @Transactional
  public ApiResponseDto<List<PermissionEntityResponseDto>> resetRolePermissions(
      String role, Integer organizationId) {
    String normalized = normalizeRole(role);
    OrganizationConfiguration configuration =
        configurationRepository
            .findByOrganization_IdAndConfigType(organizationId, "ROLE_DEFAULT_PERMISSIONS")
            .orElse(null);
    Map<String, Object> configData =
        configuration == null || configuration.getConfigData() == null
            ? new LinkedHashMap<>()
            : new LinkedHashMap<>(configuration.getConfigData());
    configData.remove(normalized);
    if (configuration != null) {
      configuration.setConfigData(configData);
      configurationRepository.save(configuration);
    }
    List<Object> defaultPermissions = rolePermissionDefaults.forRole(normalized);
    List<User> users = userRepository.findAllByOrganization_IdAndRoleIgnoreCase(organizationId, normalized);
    users.forEach(user -> user.setPermissions(new ArrayList<>(defaultPermissions)));
    userRepository.saveAll(users);
    List<PermissionEntityResponseDto> permissions =
        structured(rolePermissionDefaults.catalog(), defaultPermissions);
    return ApiResponseDto.success("Role permissions reset", permissions)
        .withExtra("permissions", permissions)
        .withExtra("role", normalized)
        .withExtra("updated_count", users.size());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<List<PermissionEntityResponseDto>> userPermissions(
      Integer id, Integer organizationId) {
    User user = requireInOrganization(id, organizationId);
    if (Set.of("STUDENT", "PARENT").contains(user.getRole().toUpperCase(Locale.ROOT))) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "This role uses role-wide permissions");
    }
    List<PermissionEntityResponseDto> permissions =
        structured(rolePermissionDefaults.catalog(), user.getPermissions());
    return ApiResponseDto.success("User permissions retrieved successfully", permissions)
        .withExtra("permissions", permissions)
        .withExtra("role", user.getRole());
  }

  @Transactional
  public ApiResponseDto<List<PermissionEntityResponseDto>> resetUserPermissions(
      Integer id, Integer organizationId) {
    User user = requireInOrganization(id, organizationId);
    if (Set.of("STUDENT", "PARENT").contains(user.getRole().toUpperCase(Locale.ROOT))) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "This role uses role-wide permissions");
    }
    List<Object> defaults = roleDefaults(user.getRole(), organizationId);
    user.setPermissions(new ArrayList<>(defaults));
    userRepository.save(user);
    List<PermissionEntityResponseDto> permissions = structured(rolePermissionDefaults.catalog(), defaults);
    return ApiResponseDto.success("Permissions reset to role defaults", permissions)
        .withExtra("permissions", permissions)
        .withExtra("role", user.getRole());
  }

  @Transactional
  public ApiResponseDto<List<PermissionEntityResponseDto>> updatePermissions(
      UserPermissionsRequestDto request, Integer organizationId) {
    Object raw = request.getPermissions() == null ? null : objectMapper.convertValue(request.getPermissions(), Object.class);
    List<Object> normalized = flatten(raw);
    if (normalized.isEmpty())
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Permissions must be a non-empty array");
    Integer id = request.getId();
    if (id != null) {
      User user = requireInOrganization(id, organizationId);
      user.setPermissions(normalized);
      userRepository.save(user);
      List<PermissionEntityResponseDto> permissions =
          structured(rolePermissionDefaults.catalog(), normalized);
      return ApiResponseDto.success("User permissions updated successfully", permissions)
          .withExtra("permissions", permissions)
          .withExtra("role", user.getRole());
    }
    String role = normalizeRole(java.util.Objects.toString(request.getRole(), null));
    saveRoleDefaults(organizationId, role, normalized);
    List<User> users = userRepository.findAllByOrganization_IdAndRoleIgnoreCase(organizationId, role);
    users.forEach(user -> user.setPermissions(new ArrayList<>(normalized)));
    userRepository.saveAll(users);
    List<PermissionEntityResponseDto> permissions =
        structured(rolePermissionDefaults.catalog(), normalized);
    return ApiResponseDto.success("Role permissions updated successfully", permissions)
        .withExtra("permissions", permissions)
        .withExtra("role", role)
        .withExtra("updated_count", users.size());
  }

  public ApiResponseDto<UrlResponseDto> uploadSignature(
      Integer userId, Integer organizationId, MultipartFile file) {
    User user = requireInOrganization(userId, organizationId);
    if (Set.of("STUDENT", "PARENT").contains(user.getRole().toUpperCase(Locale.ROOT))) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "Signatures are for staff accounts only");
    }
    String filename = signatureStorageService.store(organizationId, userId, file);
    String url = "/api/users/signature/" + userId + "/" + filename;
    user.setDigitalSignature(url);
    userRepository.save(user);
    return ApiResponseDto.success("Signature uploaded successfully", new UrlResponseDto(url));
  }

  private List<Object> roleDefaults(String role, Integer organizationId) {
    var configuration =
        configurationRepository.findByOrganization_IdAndConfigType(
            organizationId, "ROLE_DEFAULT_PERMISSIONS");
    if (configuration.isPresent() && configuration.get().getConfigData() != null) {
      Object value = configuration.get().getConfigData().get(normalizeRole(role));
      if (value instanceof List<?> permissions) return new ArrayList<>(permissions);
    }
    return rolePermissionDefaults.forRole(role);
  }

  private void saveRoleDefaults(Integer organizationId, String role, List<Object> permissions) {
    OrganizationConfiguration configuration =
        configurationRepository
            .findByOrganization_IdAndConfigType(organizationId, "ROLE_DEFAULT_PERMISSIONS")
            .orElseGet(
                () -> {
                  OrganizationConfiguration created = new OrganizationConfiguration();
                  created.setOrganization(entityManager.getReference(Organization.class, organizationId));
                  created.setConfigType("ROLE_DEFAULT_PERMISSIONS");
                  created.setConfigData(new LinkedHashMap<>());
                  created.setActive(true);
                  created.setCreatedBy(currentUserService.userId());
                  created.setCreatedAt(java.time.Instant.now());
                  created.setUpdatedAt(java.time.Instant.now());
                  return created;
                });
    Map<String, Object> configData =
        configuration.getConfigData() == null
            ? new LinkedHashMap<>()
            : new LinkedHashMap<>(configuration.getConfigData());
    configData.put(normalizeRole(role), permissions);
    configuration.setConfigData(configData);
    configuration.setUpdatedBy(currentUserService.userId());
    configuration.setUpdatedAt(java.time.Instant.now());
    configurationRepository.save(configuration);
  }

  private UserResponseDto userResponse(User user) {
    return new UserResponseDto(
        user.getId(),
        user.getFirstName(),
        user.getLastName(),
        user.getEmail(),
        user.getPhone(),
        user.getRole(),
        user.getPermissions(),
        user.getOrganization() == null ? null : user.getOrganization().getId(),
        user.isActive(),
        user.getAvatarUrl(),
        user.getDigitalSignature(),
        user.getLastLogin(),
        user.getCreatedAt());
  }

  private List<PermissionEntityResponseDto> structured(List<?> catalog, List<?> grants) {
    Set<String> granted =
        grants == null
            ? Set.of()
            : grants.stream()
                .filter(String.class::isInstance)
                .map(Object::toString)
                .map(value -> value.toUpperCase(Locale.ROOT))
                .collect(java.util.stream.Collectors.toSet());
    Map<String, Set<String>> actions = new LinkedHashMap<>();
    Map<String, Set<String>> selected = new LinkedHashMap<>();
    if (catalog != null)
      for (Object value : catalog) {
        if (!(value instanceof String permission)) continue;
        PermissionParts parts = permissionParts(permission);
        if (parts == null) continue;
        actions
            .computeIfAbsent(parts.entity(), ignored -> new java.util.TreeSet<>())
            .add(parts.action());
        if (granted.contains(permission.toUpperCase(Locale.ROOT))) {
          selected
              .computeIfAbsent(parts.entity(), ignored -> new java.util.TreeSet<>())
              .add(parts.action());
        }
      }
    return actions.entrySet().stream()
        .map(
            entry ->
                new PermissionEntityResponseDto(
                    entry.getKey(),
                    List.copyOf(entry.getValue()),
                    List.copyOf(selected.getOrDefault(entry.getKey(), Set.of()))))
        .toList();
  }

  private PermissionParts permissionParts(String input) {
    String permission = input.toUpperCase(Locale.ROOT);
    PermissionParts special = specialPermissionParts(permission);
    if (special != null) return special;
    PermissionName scoped = stripPermissionScope(permission);
    return mappedPermissionParts(scoped.name(), scoped.scope());
  }

  private PermissionParts specialPermissionParts(String permission) {
    if (permission.startsWith("VIEW_OWN_"))
      return new PermissionParts("Student Self-Service", "VIEW_" + permission.substring(9));
    if (permission.startsWith("VIEW_CHILD_"))
      return new PermissionParts("Parent Access", "VIEW_" + permission.substring(11));
    if (permission.equals("MANAGE_PROMOTION_RULES"))
      return new PermissionParts("Migration", "MANAGE_PROMOTION_RULES");
    if (permission.equals("VIEW_STANDARD_STANDARD_LEVEL"))
      return new PermissionParts("Standard", "VIEW_STANDARD_LEVEL");
    if (permission.equals("VIEW_STANDARD_SUBJECT_LEVEL"))
      return new PermissionParts("Standard", "VIEW_SUBJECT_LEVEL");
    return null;
  }

  /** Removes one terminal scope suffix before resolving the permission's display entity. */
  private PermissionName stripPermissionScope(String permission) {
    String scope = "";
    for (String[] candidate :
        new String[][] {
          {"_CLASS_SCOPE", "_CLASS_LEVEL"},
          {"_SUBJECT_SCOPE", "_SUBJECT_LEVEL"},
          {"_OWN_SCOPE", "_OWN"}
        })
      if (permission.endsWith(candidate[0])) {
        scope = candidate[1];
        permission = permission.substring(0, permission.length() - candidate[0].length());
        break;
      }
    return new PermissionName(permission, scope);
  }

  private PermissionParts mappedPermissionParts(String permission, String scope) {
    for (PermissionEntity entity : PERMISSION_ENTITIES) {
      String suffix = "_" + entity.suffix();
      if (!permission.endsWith(suffix)) continue;
      String action = permission.substring(0, permission.length() - suffix.length());
      if (action.isBlank()) continue;
      return new PermissionParts(entity.label(), action + scope);
    }
    return null;
  }

  private record PermissionParts(String entity, String action) {}

  private record PermissionName(String name, String scope) {}

  private record PermissionEntity(String suffix, String label) {}

  private List<Object> flatten(Object raw) {
    if (!(raw instanceof List<?> values)) return List.of();
    List<Object> permissions = new ArrayList<>();
    for (Object value : values) {
      if (value instanceof String permission && !permission.isBlank()) {
        permissions.add(permission.trim().toUpperCase(Locale.ROOT));
      } else if (value instanceof Map<?, ?> item) {
        Object entityValue = item.get("entity");
        Object actionsValue =
            item.containsKey("userpermission")
                ? item.get("userpermission")
                : item.get("userPermission");
        if (entityValue == null || !(actionsValue instanceof List<?> actions)) continue;
        String entity = entityValue.toString().trim().toUpperCase(Locale.ROOT);
        for (Object action : actions)
          if (action != null && !action.toString().isBlank())
            permissions.add(action.toString().trim().toUpperCase(Locale.ROOT) + "_" + entity);
      }
    }
    return permissions.stream().distinct().toList();
  }

  private String normalizeRole(String role) {
    if (role == null || role.isBlank())
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "role is required");
    return role.trim().toUpperCase(Locale.ROOT);
  }

  private Integer parseInteger(Object value) {
    if (value instanceof Number number) return number.intValue();
    if (value == null || value.toString().isBlank()) return null;
    try {
      return Integer.valueOf(value.toString());
    } catch (NumberFormatException exception) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid id");
    }
  }


  @Transactional(readOnly = true)
  public ApiResponseDto<List<UserListItemResponseDto>> listByOrganization(Integer organizationId) {
    var data =
        userRepository
            .findAllByOrganization_IdAndRoleNotInOrderByRoleAscIdAsc(
                organizationId, List.of("PARENT", "STUDENT"))
            .stream()
            .map(user -> new UserListItemResponseDto(
                user.getId(), user.getFirstName(), user.getLastName(), user.getEmail(),
                user.getPhone(), user.getRole(), user.getPermissions(), organizationId,
                user.isActive(), user.getDigitalSignature(), user.getCreatedAt()))
            .toList();
    return ApiResponseDto.success("Users retrieved successfully", data).withExtra("users", data);
  }

  @Transactional(readOnly = true)
  public UserProfileResponse getProfile(Integer id) {
    Integer organizationId = currentUserService.organizationId();
    User user =
        userRepository
            .findByIdAndOrganization_Id(id, organizationId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    Optional<Organization> organization = organizationService.findActive(organizationId);
    if (!user.isActive() || organization.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }
    return new UserProfileResponse(
        user.getId(),
        user.getFirstName(),
        user.getLastName(),
        user.getEmail(),
        user.getUserType(),
        user.getRole(),
        organizationId,
        organization.map(Organization::getName).orElse(null),
        user.isVerified(),
        user.isMustChangePassword(),
        user.getPermissions() == null ? List.of() : List.copyOf(user.getPermissions()));
  }
}
