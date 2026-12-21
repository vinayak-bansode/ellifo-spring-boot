package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.security.RequiresAnyPermission;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.service.OnlineTestManagementService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/online-tests")
@RequiredArgsConstructor
public class OnlineTestController {
  private final OnlineTestManagementService service;

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @RequiresPermission("ADD_ONLINE_TEST")
  public ApiResponseDto<?> create(@RequestBody Map<String, Object> body) {
    return service.create(body);
  }

  @GetMapping
  @RequiresPermission("VIEW_ONLINE_TEST")
  public ApiResponseDto<?> list(@RequestParam Map<String, String> query) {
    return service.list(query);
  }

  @GetMapping("/question-bank")
  @RequiresAnyPermission({"ADD_ONLINE_TEST", "EDIT_ONLINE_TEST"})
  public ApiResponseDto<?> bank(@RequestParam Map<String, String> query) {
    return service.questionBank(query);
  }

  @GetMapping("/{id}")
  @RequiresPermission("VIEW_ONLINE_TEST")
  public ApiResponseDto<?> get(@PathVariable Integer id) {
    return service.get(id);
  }

  @PutMapping("/{id}")
  @RequiresPermission("EDIT_ONLINE_TEST")
  public ApiResponseDto<?> update(@PathVariable Integer id, @RequestBody Map<String, Object> body) {
    return service.update(id, body);
  }

  @PatchMapping("/{id}/status")
  @RequiresPermission("EDIT_ONLINE_TEST")
  public ApiResponseDto<?> status(@PathVariable Integer id, @RequestBody Map<String, Object> body) {
    return service.status(id, body);
  }

  @DeleteMapping("/{id}")
  @RequiresPermission("DELETE_ONLINE_TEST")
  public ApiResponseDto<?> delete(@PathVariable Integer id) {
    return service.delete(id);
  }

  @GetMapping("/{id}/results")
  @RequiresPermission("VIEW_ONLINE_TEST")
  public ApiResponseDto<?> results(
      @PathVariable Integer id, @RequestParam Map<String, String> query) {
    return service.results(id, query);
  }
}
