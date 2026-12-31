package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.DocTemplateRequestDto;
import com.ellifo.backend.dto.DocTemplateResponseDto;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.DocTemplateService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.constraints.NotBlank;
import org.springframework.validation.annotation.Validated;

@RestController
@Validated
@RequiredArgsConstructor
@RequestMapping("/templates")
public class DocTemplateController {
  private static final MediaType XLSX_MEDIA_TYPE =
      MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
  private final DocTemplateService docTemplateService;

  @PostMapping({"", "/", "/create"})
  @RequiresRole("ADMIN")
  @RequiresPermission("ADD_DOC_TEMPLATE")
  public ResponseEntity<ApiResponseDto<DocTemplateResponseDto>> create(
      @jakarta.validation.Valid @RequestBody DocTemplateRequestDto request) {
    return ResponseEntity.status(201).body(docTemplateService.create(request));
  }

  @GetMapping(value = {"", "/", "/list"}, produces = MediaType.APPLICATION_JSON_VALUE)
  public ApiResponseDto<?> list() {
    return docTemplateService.listForCurrentOrganization();
  }

  @GetMapping("/search")
  public ApiResponseDto<?> search(@NotBlank @RequestParam String query) {
    return docTemplateService.search(query);
  }

  @GetMapping("/favorites")
  public ApiResponseDto<?> favorites() {
    return docTemplateService.byFilter(
        "is_favorite", "true", "Favorite templates fetched successfully");
  }

  @GetMapping("/premium")
  public ApiResponseDto<?> premium() {
    return docTemplateService.byFilter(
        "is_premium", "true", "Premium templates fetched successfully");
  }

  @GetMapping("/type/{type}")
  public ApiResponseDto<?> byType(@PathVariable String type) {
    return docTemplateService.byFilter("type", type, "Templates fetched by type successfully");
  }

  @GetMapping("/category/{category}")
  public ApiResponseDto<?> byCategory(@PathVariable String category) {
    return docTemplateService.byFilter(
        "category", category, "Templates fetched by category successfully");
  }

  @GetMapping("/status/{status}")
  public ApiResponseDto<?> byStatus(@PathVariable String status) {
    return docTemplateService.byFilter(
        "status", status, "Templates fetched by status successfully");
  }

  @GetMapping("/download/{filename}")
  public ResponseEntity<byte[]> download(@PathVariable String filename) {
    return ResponseEntity.ok()
        .contentType(XLSX_MEDIA_TYPE)
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
        .body(docTemplateService.download(filename));
  }

  @GetMapping("/{id}")
  public ApiResponseDto<?> get(@PathVariable Integer id) {
    return docTemplateService.get(id);
  }

  @PutMapping("/{id}")
  @RequiresPermission("EDIT_DOC_TEMPLATE")
  public ApiResponseDto<?> update(
      @PathVariable Integer id, @jakarta.validation.Valid @RequestBody DocTemplateRequestDto request) {
    return docTemplateService.update(id, request);
  }

  @PatchMapping("/{id}/favorite")
  @RequiresPermission("EDIT_DOC_TEMPLATE")
  public ApiResponseDto<?> toggleFavorite(@PathVariable Integer id) {
    return docTemplateService.toggleFavorite(id);
  }

  @DeleteMapping("/{id}")
  @RequiresPermission("DELETE_DOC_TEMPLATE")
  public ApiResponseDto<?> delete(@PathVariable Integer id) {
    return docTemplateService.delete(id);
  }
}
