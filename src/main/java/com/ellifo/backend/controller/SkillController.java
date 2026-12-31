package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.SkillListQueryDto;
import com.ellifo.backend.dto.SkillRequestDto;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.SkillService;
import com.ellifo.backend.service.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/skills")
@RequiredArgsConstructor
public class SkillController {
  private final SkillService service;
  private final CurrentUserService currentUserService;

  @PostMapping({"", "/", "/create"})
  @ResponseStatus(HttpStatus.CREATED)
  @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
  @RequiresPermission(value = "ADD_SKILL", allowScoped = true)
  public ApiResponseDto<?> create(@jakarta.validation.Valid @RequestBody SkillRequestDto body) {
    return service.create(body);
  }

  @GetMapping(value = {"", "/", "/list"}, produces = org.springframework.http.MediaType.APPLICATION_JSON_VALUE)
  public ApiResponseDto<?> all(@jakarta.validation.Valid @ModelAttribute SkillListQueryDto query) {
    if (query.getAcademicYearId() == null)
      query.setAcademicYearId(currentUserService.academicYearId());
    return service.all(query);
  }

  @GetMapping("/{id}")
  public ApiResponseDto<?> get(@PathVariable Integer id) {
    return service.get(id);
  }

  @PutMapping("/{id}")
  @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
  @RequiresPermission(value = "EDIT_SKILL", allowScoped = true)
  public ApiResponseDto<?> update(@PathVariable Integer id, @jakarta.validation.Valid @RequestBody SkillRequestDto body) {
    return service.update(id, body);
  }

  @DeleteMapping("/{id}")
  @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
  @RequiresPermission(value = "DELETE_SKILL", allowScoped = true)
  public ApiResponseDto<?> delete(@PathVariable Integer id) {
    return service.delete(id);
  }
}
