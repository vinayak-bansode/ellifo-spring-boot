package com.ellifo.backend.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public class RolePermissionDefaults {
  private final Map<String, List<String>> defaults;

  public RolePermissionDefaults(ObjectMapper objectMapper) {
    try (var input = new ClassPathResource("role-default-permissions.json").getInputStream()) {
      defaults = objectMapper.readValue(input, new TypeReference<>() {
      });
      defaults.forEach((role, permissions) -> {
        for (String permission : permissions) {
          if (permission == null || !permission.matches("[A-Z][A-Z0-9_]+"))
            throw new IllegalStateException("Invalid default permission for role " + role);
        }
      });
    } catch (IOException exception) {
      throw new IllegalStateException("Could not load role permission defaults", exception);
    }
  }

  public List<Object> forRole(String role) {
    if (role == null)
      return List.of();
    return defaults.getOrDefault(role.trim().toUpperCase(Locale.ROOT), List.of()).stream()
        .map(permission -> (Object) permission)
        .toList();
  }

  public List<Object> catalog() {
    return defaults.values().stream()
        .flatMap(List::stream)
        .distinct()
        .map(permission -> (Object) permission)
        .toList();
  }
}
