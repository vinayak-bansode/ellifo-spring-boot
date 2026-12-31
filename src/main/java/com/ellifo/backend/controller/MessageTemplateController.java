package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.MessageTemplateRequestDto;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.service.MessageTemplateService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/message-templates")
@RequiredArgsConstructor
public class MessageTemplateController {
  private final MessageTemplateService service;

  @GetMapping(value = {"", "/", "/list"}, produces = org.springframework.http.MediaType.APPLICATION_JSON_VALUE)
  @RequiresPermission("VIEW_NOTIFICATION")
  public ApiResponseDto<?> list(@RequestParam(required=false) String channel,
      @RequestParam(required=false) Boolean active) {
    return service.list(channel, active);
  }

  @GetMapping("/{id}")
  @RequiresPermission("VIEW_NOTIFICATION")
  public ApiResponseDto<?> get(@PathVariable Integer id) {
    return service.get(id);
  }

  @PostMapping({"", "/", "/create"})
  @ResponseStatus(HttpStatus.CREATED)
  @RequiresPermission("SEND_NOTIFICATION")
  public ApiResponseDto<?> create(@org.springframework.validation.annotation.Validated(MessageTemplateRequestDto.Create.class) @RequestBody MessageTemplateRequestDto body) {
    return service.create(body);
  }

  @PutMapping("/{id}")
  @RequiresPermission("SEND_NOTIFICATION")
  public ApiResponseDto<?> update(@PathVariable Integer id, @jakarta.validation.Valid @RequestBody MessageTemplateRequestDto body) {
    return service.update(id, body);
  }

  @DeleteMapping("/{id}")
  @RequiresPermission("SEND_NOTIFICATION")
  public ApiResponseDto<?> delete(@PathVariable Integer id) {
    return service.delete(id);
  }
}
