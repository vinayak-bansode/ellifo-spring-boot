package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.SyncCheckRequestDto;
import com.ellifo.backend.service.SyncService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/sync")
@RequiredArgsConstructor
public class SyncController {

  private final SyncService service;

  @PostMapping("/check")
  public ApiResponseDto<?> checkSynchronizationStatus(@jakarta.validation.Valid @RequestBody(required = false) SyncCheckRequestDto body) {
    return service.checkSynchronizationStatus(body);
  }
}
