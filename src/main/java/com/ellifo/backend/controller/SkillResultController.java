package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.SkillResultListQueryDto;
import com.ellifo.backend.dto.SkillResultRequestDto;
import com.ellifo.backend.dto.BulkSkillResultsRequestDto;
import com.ellifo.backend.dto.SkillResultPublishRequestDto;
import com.ellifo.backend.security.RequiresAnyPermission;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.SkillResultService;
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
  public ApiResponseDto<?> record(@jakarta.validation.Valid @RequestBody SkillResultRequestDto body) {
    return service.record(body);
  }

  @PostMapping("/bulk-record")
  @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
  @RequiresAnyPermission(
      value = {"ADD_SKILL", "EDIT_SKILL"},
      allowScoped = true)
  public ApiResponseDto<?> bulkRecord(@jakarta.validation.Valid @RequestBody BulkSkillResultsRequestDto body) {
    return service.bulkRecord(body);
  }

  @PostMapping("/publish")
  @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
  @RequiresAnyPermission(
      value = {"ADD_SKILL", "EDIT_SKILL"},
      allowScoped = true)
  public ApiResponseDto<?> publish(@jakarta.validation.Valid @RequestBody SkillResultPublishRequestDto body) {
    return service.publish(body);
  }

  @GetMapping(value = {"", "/", "/list"}, produces = org.springframework.http.MediaType.APPLICATION_JSON_VALUE)
  public ApiResponseDto<?> list(@jakarta.validation.Valid @ModelAttribute SkillResultListQueryDto query) {
    return service.list(query);
  }

  @GetMapping("/student/{studentId}")
  public ApiResponseDto<?> student(
      @PathVariable Integer studentId, @jakarta.validation.Valid @ModelAttribute SkillResultListQueryDto query) {
    query.setStudentId(studentId);
    return service.list(query);
  }
}
