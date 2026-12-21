package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.service.MessageTemplateService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/message-templates")
@RequiredArgsConstructor
public class MessageTemplateController {
  private final MessageTemplateService service;

  @GetMapping
  @RequiresPermission("VIEW_NOTIFICATION")
  public ApiResponseDto<?> list(@RequestParam Map<String, String> query) {
    return service.list(query);
  }

  @GetMapping("/{id}")
  @RequiresPermission("VIEW_NOTIFICATION")
  public ApiResponseDto<?> get(@PathVariable Integer id) {
    return service.get(id);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @RequiresPermission("SEND_NOTIFICATION")
  public ApiResponseDto<?> create(@RequestBody Map<String, Object> body) {
    return service.create(body);
  }

  @PutMapping("/{id}")
  @RequiresPermission("SEND_NOTIFICATION")
  public ApiResponseDto<?> update(@PathVariable Integer id, @RequestBody Map<String, Object> body) {
    return service.update(id, body);
  }

  @DeleteMapping("/{id}")
  @RequiresPermission("SEND_NOTIFICATION")
  public ApiResponseDto<?> delete(@PathVariable Integer id) {
    return service.delete(id);
  }
}
