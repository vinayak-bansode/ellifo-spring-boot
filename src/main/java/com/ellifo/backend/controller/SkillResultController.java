package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.security.RequiresAnyPermission;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.SkillResultService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/skill-results")
@RequiredArgsConstructor
public class SkillResultController {
  private final SkillResultService service;

  @PostMapping("/record")
  @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
  @RequiresAnyPermission(
      value = {"ADD_SKILL", "EDIT_SKILL"},
      allowScoped = true)
  public ApiResponseDto<?> record(@RequestBody Map<String, Object> body) {
    return service.record(body);
  }

  @PostMapping("/bulk-record")
  @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
  @RequiresAnyPermission(
      value = {"ADD_SKILL", "EDIT_SKILL"},
      allowScoped = true)
  public ApiResponseDto<?> bulkRecord(@RequestBody Map<String, Object> body) {
    return service.bulkRecord(body);
  }

  @PostMapping("/publish")
  @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
  @RequiresAnyPermission(
      value = {"ADD_SKILL", "EDIT_SKILL"},
      allowScoped = true)
  public ApiResponseDto<?> publish(@RequestBody Map<String, Object> body) {
    return service.publish(body);
  }

  @GetMapping
  public ApiResponseDto<?> list(@RequestParam Map<String, String> query) {
    return service.list(query);
  }

  @GetMapping("/student/{studentId}")
  public ApiResponseDto<?> student(
      @PathVariable Integer studentId, @RequestParam Map<String, String> query) {
    query.put("student_id", studentId.toString());
    return service.list(query);
  }
}
