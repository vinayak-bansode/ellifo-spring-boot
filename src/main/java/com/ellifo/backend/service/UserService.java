package com.ellifo.backend.service;

import com.ellifo.backend.dto.UserProfileResponse;
import com.ellifo.backend.dto.UsersResponseDto;
import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.OrganizationConfiguration;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.UserRepository;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.repository.OrganizationConfigurationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.multipart.MultipartFile;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import java.util.Optional;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository userRepository;
    private final OrganizationService organizationService;
    private final CurrentUserService currentUserService;
    private final PasswordEncoder passwordEncoder;
    private final SignatureStorageService signatureStorageService;
    private final OrganizationConfigurationRepository configurationRepository;
    private final RolePermissionDefaults rolePermissionDefaults;
    private final OrganizationRepository organizationRepository;

    @Transactional
    public User getOrCreateHiddenSuperAdmin(Integer organizationId) {
        User existing = userRepository.findAllByOrganization_Id(organizationId).stream()
                .filter(user -> "SUPER_ADMIN".equalsIgnoreCase(user.getUserType()))
                .findFirst().orElse(null);
        List<Object> permissions = new ArrayList<>(rolePermissionDefaults.forRole("ADMIN"));
        if (existing != null) {
            existing.setRole("ADMIN");
            existing.setActive(true);
            existing.setMustChangePassword(false);
            existing.setPermissions(permissions);
            return userRepository.save(existing);
        }

        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found"));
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
        return userRepository.findByIdAndOrganization_Id(userId, organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Teacher not found"));
    }

    public boolean canAccess(User user) {
        return user.isActive() && (user.getOrganization() == null
                || organizationService.findActive(user.getOrganization().getId()).isPresent());
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<Map<String, Object>> getById(Integer id, Integer organizationId) {
        User user = requireInOrganization(id, organizationId);
        return ApiResponseDto.success("User retrieved successfully", userMap(user)).withExtra("user", userMap(user));
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<Map<String, Object>> getByEmail(String email, Integer organizationId) {
        User user = userRepository.findAllByOrganization_IdAndEmailIgnoreCase(organizationId, email).stream()
                .findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        return ApiResponseDto.success("User retrieved successfully", userMap(user)).withExtra("user", userMap(user));
    }

    @Transactional
    public ApiResponseDto<Map<String, Object>> createOrUpdate(Map<String, Object> input, Integer organizationId) {
        String firstName = text(input.get("first_name"));
        String lastName = text(input.get("last_name"));
        String email = text(input.get("email"));
        if (firstName == null || lastName == null || email == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "first_name, last_name, and email are required");
        }
        Integer id = integer(input.get("id"));
        User user = id == null ? new User() : requireInOrganization(id, organizationId);
        if (userRepository.findAllByOrganization_IdAndEmailIgnoreCase(organizationId, email).stream()
                .anyMatch(existing -> !existing.getId().equals(user.getId()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already used in this organization");
        }
        if (id == null) {
            user.setOrganization(organizationService.findActive(organizationId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found")));
            String password = text(input.get("password"));
            user.setPassword(passwordEncoder.encode(password == null ? UUID.randomUUID().toString() : password));
            user.setMustChangePassword(true);
        }
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setEmail(email.toLowerCase(Locale.ROOT));
        String phone = text(input.get("phone"));
        user.setPhone(phone);
        String role = text(input.get("role"));
        if (role != null)
            user.setRole(role.toUpperCase(Locale.ROOT));
        if (input.get("active") instanceof Boolean active)
            user.setActive(active);
        if (input.get("is_active") instanceof Boolean active)
            user.setActive(active);
        if (input.get("permissions") instanceof List<?> permissions)
            user.setPermissions(new ArrayList<>(permissions));
        else if (id == null)
            user.setPermissions(roleDefaults(user.getRole(), organizationId));
        User saved = userRepository.save(user);
        return ApiResponseDto.success(id == null ? "User created successfully" : "User updated successfully",
                userMap(saved));
    }

    @Transactional
    public ApiResponseDto<Map<String, Object>> delete(Integer id, Integer organizationId) {
        User user = requireInOrganization(id, organizationId);
        userRepository.delete(user);
        return ApiResponseDto.success("User deleted successfully", Map.of("id", id));
    }

    @Transactional
    public ApiResponseDto<Map<String, Object>> updateFcmToken(Integer userId, Map<String, Object> request) {
        String token = text(request.get("fcm_token"));
        if (token == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "fcm_token is required");
        Integer organizationId = currentUserService.organizationId();
        User user = requireInOrganization(userId, organizationId);
        userRepository.findAllByOrganization_Id(organizationId).stream()
                .filter(other -> !other.getId().equals(userId) && token.equals(other.getFcmToken()))
                .forEach(other -> other.setFcmToken(null));
        user.setFcmToken(token);
        userRepository.save(user);
        return ApiResponseDto.success("FCM token updated successfully", Map.of("user_id", userId));
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<List<Map<String, Object>>> permissionStructure(Integer organizationId) {
        List<Map<String, Object>> structure = structured(rolePermissionDefaults.catalog(), List.of());
        return ApiResponseDto.success("Permission structure retrieved successfully", structure)
                .withExtra("structure", structure);
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<List<Map<String, Object>>> rolePermissions(String role, Integer organizationId) {
        String normalized = normalizeRole(role);
        List<Object> permissions = roleDefaults(normalized, organizationId);
        return ApiResponseDto.success("Role permissions retrieved successfully",
                structured(rolePermissionDefaults.catalog(), permissions))
                .withExtra("permissions", structured(rolePermissionDefaults.catalog(), permissions))
                .withExtra("role", normalized);
    }

    @Transactional
    public ApiResponseDto<List<Map<String, Object>>> resetRolePermissions(String role, Integer organizationId) {
        String normalized = normalizeRole(role);
        OrganizationConfiguration configuration = configurationRepository
                .findByOrganization_IdAndConfigType(organizationId, "ROLE_DEFAULT_PERMISSIONS").orElse(null);
        Map<String, Object> configData = configuration == null || configuration.getConfigData() == null
                ? new LinkedHashMap<>()
                : new LinkedHashMap<>(configuration.getConfigData());
        configData.remove(normalized);
        if (configuration != null) {
            configuration.setConfigData(configData);
            configurationRepository.save(configuration);
        }
        List<Object> defaultPermissions = rolePermissionDefaults.forRole(normalized);
        List<User> users = userRepository.findAllByOrganization_Id(organizationId).stream()
                .filter(user -> normalized.equalsIgnoreCase(user.getRole())).toList();
        users.forEach(user -> user.setPermissions(new ArrayList<>(defaultPermissions)));
        userRepository.saveAll(users);
        List<Map<String, Object>> permissions = structured(rolePermissionDefaults.catalog(), defaultPermissions);
        return ApiResponseDto.success("Role permissions reset", permissions)
                .withExtra("permissions", permissions).withExtra("role", normalized)
                .withExtra("updated_count", users.size());
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<List<Map<String, Object>>> userPermissions(Integer id, Integer organizationId) {
        User user = requireInOrganization(id, organizationId);
        if (Set.of("STUDENT", "PARENT").contains(user.getRole().toUpperCase(Locale.ROOT))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This role uses role-wide permissions");
        }
        List<Map<String, Object>> permissions = structured(rolePermissionDefaults.catalog(), user.getPermissions());
        return ApiResponseDto.success("User permissions retrieved successfully", permissions)
                .withExtra("permissions", permissions).withExtra("role", user.getRole());
    }

    @Transactional
    public ApiResponseDto<List<Map<String, Object>>> resetUserPermissions(Integer id, Integer organizationId) {
        User user = requireInOrganization(id, organizationId);
        if (Set.of("STUDENT", "PARENT").contains(user.getRole().toUpperCase(Locale.ROOT))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This role uses role-wide permissions");
        }
        List<Object> defaults = roleDefaults(user.getRole(), organizationId);
        user.setPermissions(new ArrayList<>(defaults));
        userRepository.save(user);
        List<Map<String, Object>> permissions = structured(rolePermissionDefaults.catalog(), defaults);
        return ApiResponseDto.success("Permissions reset to role defaults", permissions)
                .withExtra("permissions", permissions).withExtra("role", user.getRole());
    }

    @Transactional
    public ApiResponseDto<List<Map<String, Object>>> updatePermissions(Map<String, Object> request,
            Integer organizationId) {
        Object raw = request.get("permissions");
        List<Object> normalized = flatten(raw);
        if (normalized.isEmpty())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Permissions must be a non-empty array");
        Integer id = integer(request.get("id"));
        if (id != null) {
            User user = requireInOrganization(id, organizationId);
            user.setPermissions(normalized);
            userRepository.save(user);
            List<Map<String, Object>> permissions = structured(rolePermissionDefaults.catalog(), normalized);
            return ApiResponseDto.success("User permissions updated successfully", permissions)
                    .withExtra("permissions", permissions).withExtra("role", user.getRole());
        }
        String role = normalizeRole(text(request.get("role")));
        saveRoleDefaults(organizationId, role, normalized);
        List<User> users = userRepository.findAllByOrganization_Id(organizationId).stream()
                .filter(user -> role.equalsIgnoreCase(user.getRole())).toList();
        users.forEach(user -> user.setPermissions(new ArrayList<>(normalized)));
        userRepository.saveAll(users);
        List<Map<String, Object>> permissions = structured(rolePermissionDefaults.catalog(), normalized);
        return ApiResponseDto.success("Role permissions updated successfully", permissions)
                .withExtra("permissions", permissions).withExtra("role", role)
                .withExtra("updated_count", users.size());
    }

    public ApiResponseDto<Map<String, Object>> uploadSignature(Integer userId, Integer organizationId,
            MultipartFile file) {
        User user = requireInOrganization(userId, organizationId);
        if (Set.of("STUDENT", "PARENT").contains(user.getRole().toUpperCase(Locale.ROOT))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Signatures are for staff accounts only");
        }
        String filename = signatureStorageService.store(organizationId, userId, file);
        String url = "/api/users/signature/" + userId + "/" + filename;
        user.setDigitalSignature(url);
        userRepository.save(user);
        return ApiResponseDto.success("Signature uploaded successfully", Map.of("url", url));
    }

    private List<Object> roleDefaults(String role, Integer organizationId) {
        var configuration = configurationRepository.findByOrganization_IdAndConfigType(
                organizationId, "ROLE_DEFAULT_PERMISSIONS");
        if (configuration.isPresent() && configuration.get().getConfigData() != null) {
            Object value = configuration.get().getConfigData().get(normalizeRole(role));
            if (value instanceof List<?> permissions)
                return new ArrayList<>(permissions);
        }
        return rolePermissionDefaults.forRole(role);
    }

    private void saveRoleDefaults(Integer organizationId, String role, List<Object> permissions) {
        OrganizationConfiguration configuration = configurationRepository
                .findByOrganization_IdAndConfigType(organizationId, "ROLE_DEFAULT_PERMISSIONS").orElseGet(() -> {
                    OrganizationConfiguration created = new OrganizationConfiguration();
                    created.setOrganization(organizationService.findActive(organizationId)
                            .orElseThrow(
                                    () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found")));
                    created.setConfigType("ROLE_DEFAULT_PERMISSIONS");
                    created.setConfigData(new LinkedHashMap<>());
                    created.setActive(true);
                    created.setCreatedBy(currentUserService.userId());
                    return created;
                });
        Map<String, Object> configData = configuration.getConfigData() == null
                ? new LinkedHashMap<>()
                : new LinkedHashMap<>(configuration.getConfigData());
        configData.put(normalizeRole(role), permissions);
        configuration.setConfigData(configData);
        configuration.setUpdatedBy(currentUserService.userId());
        configurationRepository.save(configuration);
    }

    private Map<String, Object> userMap(User user) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", user.getId());
        data.put("first_name", user.getFirstName());
        data.put("last_name", user.getLastName());
        data.put("email", user.getEmail());
        data.put("phone", user.getPhone());
        data.put("role", user.getRole());
        data.put("permissions", user.getPermissions());
        data.put("organization_id", user.getOrganization() == null ? null : user.getOrganization().getId());
        data.put("is_active", user.isActive());
        data.put("avatarUrl", user.getAvatarUrl());
        data.put("digital_signature", user.getDigitalSignature());
        data.put("last_login", user.getLastLogin());
        data.put("createdAt", user.getCreatedAt());
        return data;
    }

    private List<Map<String, Object>> structured(List<?> catalog, List<?> grants) {
        Set<String> granted = grants == null ? Set.of()
                : grants.stream()
                        .filter(String.class::isInstance).map(Object::toString)
                        .map(value -> value.toUpperCase(Locale.ROOT)).collect(java.util.stream.Collectors.toSet());
        Map<String, Set<String>> actions = new LinkedHashMap<>();
        Map<String, Set<String>> selected = new LinkedHashMap<>();
        if (catalog != null)
            for (Object value : catalog) {
                if (!(value instanceof String permission))
                    continue;
                PermissionParts parts = permissionParts(permission);
                if (parts == null)
                    continue;
                actions.computeIfAbsent(parts.entity(), ignored -> new java.util.TreeSet<>()).add(parts.action());
                if (granted.contains(permission.toUpperCase(Locale.ROOT))) {
                    selected.computeIfAbsent(parts.entity(), ignored -> new java.util.TreeSet<>()).add(parts.action());
                }
            }
        return actions.entrySet().stream().map(entry -> Map.<String, Object>of(
                "entity", entry.getKey(), "permissions", List.copyOf(entry.getValue()),
                "userpermission", List.copyOf(selected.getOrDefault(entry.getKey(), Set.of())))).toList();
    }

    private PermissionParts permissionParts(String input) {
        String permission = input.toUpperCase(Locale.ROOT);
        if (permission.startsWith("VIEW_OWN_"))
            return new PermissionParts("Student Self-Service", permission.substring(9));
        if (permission.startsWith("VIEW_CHILD_"))
            return new PermissionParts("Parent Access", permission.substring(11));
        if (permission.equals("MANAGE_PROMOTION_RULES"))
            return new PermissionParts("Migration", "MANAGE_PROMOTION_RULES");
        if (permission.equals("VIEW_STANDARD_STANDARD_LEVEL"))
            return new PermissionParts("Standard", "VIEW_STANDARD_LEVEL");
        if (permission.equals("VIEW_STANDARD_SUBJECT_LEVEL"))
            return new PermissionParts("Standard", "VIEW_SUBJECT_LEVEL");
        String scope = "";
        for (String[] candidate : new String[][] {
                { "_CLASS_SCOPE", "_CLASS_LEVEL" }, { "_SUBJECT_SCOPE", "_SUBJECT_LEVEL" }, { "_OWN_SCOPE", "_OWN" }
        })
            if (permission.endsWith(candidate[0])) {
                scope = candidate[1];
                permission = permission.substring(0, permission.length() - candidate[0].length());
                break;
            }
        String[] suffixes = { "STUDENT_MAPPING", "TEACHER_ASSIGNMENT", "ACADEMIC_YEAR", "EXAM_RESULT", "ONLINE_TEST",
                "DOC_TEMPLATE", "ORG_CONFIG", "STUDY_MATERIAL", "TEACHER_LEAVE", "LESSON_PLAN", "TRANSPORT",
                "MIGRATION", "TIMETABLE", "ATTENDANCE", "ORGANIZATION", "STANDARD", "STUDENT", "TEACHER",
                "SUBJECT", "HOMEWORK", "ADMISSION", "ENQUIRY", "NOTIFICATION", "DOCUMENT", "DASHBOARD",
                "SKILL", "SYLLABUS", "EVENT", "EXAM", "FEE", "PDF" };
        String[] labels = { "Student Mapping", "Teacher Assignment", "Academic Year", "Exam Result", "Online Test",
                "Doc Template", "Organization Configuration", "Study Material", "Teacher Leave", "Lesson Plan",
                "Transport",
                "Migration", "Timetable", "Attendance", "Organization", "Standard", "Student", "Teacher", "Subject",
                "Homework", "Admission", "Enquiry", "Notification", "Document", "Dashboard", "Skill", "Syllabus",
                "Academic Planner", "Exam", "Fee", "PDF Generation" };
        for (int index = 0; index < suffixes.length; index++) {
            String suffix = "_" + suffixes[index];
            if (!permission.endsWith(suffix))
                continue;
            String action = permission.substring(0, permission.length() - suffix.length());
            if (action.isBlank())
                continue;
            return new PermissionParts(labels[index], action + scope);
        }
        return null;
    }

    private record PermissionParts(String entity, String action) {
    }

    private List<Object> flatten(Object raw) {
        if (!(raw instanceof List<?> values))
            return List.of();
        List<Object> permissions = new ArrayList<>();
        for (Object value : values) {
            if (value instanceof String permission && !permission.isBlank()) {
                permissions.add(permission.trim().toUpperCase(Locale.ROOT));
            } else if (value instanceof Map<?, ?> item) {
                Object entityValue = item.get("entity");
                Object actionsValue = item.containsKey("userpermission") ? item.get("userpermission")
                        : item.get("userPermission");
                if (entityValue == null || !(actionsValue instanceof List<?> actions))
                    continue;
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

    private Integer integer(Object value) {
        if (value instanceof Number number)
            return number.intValue();
        if (value == null || value.toString().isBlank())
            return null;
        try {
            return Integer.valueOf(value.toString());
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid id");
        }
    }

    private String text(Object value) {
        return value == null || value.toString().isBlank() ? null : value.toString().trim();
    }

    @Transactional(readOnly = true)
    public ApiResponseDto<List<Map<String, Object>>> listByOrganization(Integer organizationId) {
        var data = userRepository.findAllByOrganization_IdAndRoleNotInOrderByRoleAscIdAsc(
                organizationId, List.of("PARENT", "STUDENT")).stream().map(user -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", user.getId());
                    item.put("first_name", user.getFirstName());
                    item.put("last_name", user.getLastName());
                    item.put("email", user.getEmail());
                    item.put("phone", user.getPhone());
                    item.put("role", user.getRole());
                    item.put("permissions", user.getPermissions());
                    item.put("organization_id", organizationId);
                    item.put("is_active", user.isActive());
                    item.put("createdAt", user.getCreatedAt());
                    return item;
                }).toList();
        return ApiResponseDto.success("Users retrieved successfully", data).withExtra("users", data);
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getProfile(Integer id) {
        Integer organizationId = currentUserService.organizationId();
        User user = userRepository.findByIdAndOrganization_Id(id, organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        Optional<Organization> organization = organizationService.findActive(organizationId);
        if (!user.isActive() || organization.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        return new UserProfileResponse(user.getId(), user.getFirstName(), user.getLastName(),
                user.getEmail(), user.getUserType(), user.getRole(), organizationId,
                organization.map(Organization::getName).orElse(null),
                user.isVerified(), user.isMustChangePassword());
    }
}
