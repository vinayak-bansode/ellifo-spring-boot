package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.service.OrganizationConfigurationService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/configs")
@RequiredArgsConstructor
public class OrganizationConfigurationController {
  private final OrganizationConfigurationService service;

  @GetMapping
  public ApiResponseDto<?> list(@RequestParam Map<String, String> q) {
    return service.list(q);
  }

  @PostMapping
  @RequiresPermission("MANAGE_ORG_CONFIG")
  public ApiResponseDto<?> create(@RequestBody Map<String, Object> body) {
    return service.create(body);
  }

  @PatchMapping("/activate")
  @RequiresPermission("MANAGE_ORG_CONFIG")
  public ApiResponseDto<?> activateBody(@RequestBody Map<String, Object> body) {
    return service.setActive(body.get("id"), true);
  }

  @PatchMapping("/deactivate")
  @RequiresPermission("MANAGE_ORG_CONFIG")
  public ApiResponseDto<?> deactivateBody(@RequestBody Map<String, Object> body) {
    return service.setActive(body.get("id"), false);
  }

  @PostMapping("/type/{configType}")
  @RequiresPermission("MANAGE_ORG_CONFIG")
  public ApiResponseDto<?> upsert(
      @PathVariable String configType, @RequestBody Map<String, Object> body) {
    return service.upsert(configType, body);
  }

  @GetMapping("/type/{configType}")
  public ApiResponseDto<?> byType(@PathVariable String configType) {
    return service.getByType(configType);
  }

  @GetMapping("/{id}")
  @RequiresPermission("VIEW_ORG_CONFIG")
  public ApiResponseDto<?> byId(@PathVariable Integer id) {
    return service.getById(id);
  }

  @PutMapping("/{id}")
  @RequiresPermission("MANAGE_ORG_CONFIG")
  public ApiResponseDto<?> update(@PathVariable Integer id, @RequestBody Map<String, Object> body) {
    return service.update(id, body);
  }

  @DeleteMapping("/{id}")
  @RequiresPermission("MANAGE_ORG_CONFIG")
  public ApiResponseDto<?> delete(@PathVariable Integer id) {
    return service.delete(id);
  }

  @PatchMapping("/{id}/activate")
  @RequiresPermission("MANAGE_ORG_CONFIG")
  public ApiResponseDto<?> activate(@PathVariable Integer id) {
    return service.setActive(id, true);
  }

  @PatchMapping("/{id}/deactivate")
  @RequiresPermission("MANAGE_ORG_CONFIG")
  public ApiResponseDto<?> deactivate(@PathVariable Integer id) {
    return service.setActive(id, false);
  }
}
