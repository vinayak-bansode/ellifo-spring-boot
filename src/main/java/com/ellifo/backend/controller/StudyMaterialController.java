package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.security.RequiresAnyPermission;
import com.ellifo.backend.service.StudyMaterialService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/study-materials")
@RequiredArgsConstructor
public class StudyMaterialController {
  private final StudyMaterialService service;

  @GetMapping
  public ApiResponseDto<?> list(@RequestParam Map<String, String> q) {
    return service.list(q);
  }

  @GetMapping("/{id}")
  public ApiResponseDto<?> get(@PathVariable Integer id) {
    return service.get(id);
  }

  @PostMapping("/upload")
  @RequiresAnyPermission({"ADD_STUDY_MATERIAL", "EDIT_STUDY_MATERIAL"})
  public ApiResponseDto<?> upload(@RequestPart("file") MultipartFile file) {
    return service.upload(file);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @RequiresAnyPermission({"ADD_STUDY_MATERIAL", "EDIT_STUDY_MATERIAL"})
  public ApiResponseDto<?> create(@RequestBody Map<String, Object> b) {
    return service.create(b);
  }

  @PutMapping("/{id}")
  @RequiresAnyPermission({"EDIT_STUDY_MATERIAL", "ADD_STUDY_MATERIAL"})
  public ApiResponseDto<?> update(@PathVariable Integer id, @RequestBody Map<String, Object> b) {
    return service.update(id, b);
  }

  @DeleteMapping("/{id}")
  @RequiresAnyPermission({"DELETE_STUDY_MATERIAL", "EDIT_STUDY_MATERIAL"})
  public ApiResponseDto<?> delete(@PathVariable Integer id) {
    return service.delete(id);
  }
}
