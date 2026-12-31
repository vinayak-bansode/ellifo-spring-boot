package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.NotificationSendRequestDto;
import com.ellifo.backend.dto.NotificationPreferencesRequestDto;
import com.ellifo.backend.service.NotificationService;
import com.ellifo.backend.security.RequiresPermission;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.validation.annotation.Validated;

@RestController
@Validated
@RequestMapping("/notifications")
@RequiredArgsConstructor
public class NotificationController {
  private final NotificationService service;

  @PostMapping("/send")
  @RequiresPermission("SEND_NOTIFICATION")
  public ApiResponseDto<?> send(@jakarta.validation.Valid @RequestBody NotificationSendRequestDto body) {
    return service.send(body);
  }

  @GetMapping(value = {"", "/", "/list"}, produces = org.springframework.http.MediaType.APPLICATION_JSON_VALUE)
  public ApiResponseDto<?> list(@RequestParam(required = false) String type,
      @Min(1) @Max(100) @RequestParam(defaultValue = "20") int limit,
      @Min(0) @RequestParam(defaultValue = "0") int offset) {
    return service.list(type, limit, offset);
  }

  @GetMapping("/preferences")
  public ApiResponseDto<?> preferences() {
    return service.preferences();
  }

  @PutMapping("/preferences")
  public ApiResponseDto<?> updatePreferences(@jakarta.validation.Valid @RequestBody NotificationPreferencesRequestDto body) {
    return service.updatePreferences(body);
  }

  @GetMapping("/{id}")
  public ApiResponseDto<?> get(@PathVariable Integer id) {
    return service.get(id);
  }
}
