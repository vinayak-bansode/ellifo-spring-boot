package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.SyllabusMappingListQueryDto;
import com.ellifo.backend.dto.SyllabusDependenciesQueryDto;
import com.ellifo.backend.dto.SyllabusUploadBlockQueryDto;
import com.ellifo.backend.dto.SyllabusRequestDto;
import com.ellifo.backend.security.RequiresAnyPermission;
import com.ellifo.backend.service.SyllabusManagementService;
import com.ellifo.backend.service.CurrentUserService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/syllabi")
@RequiredArgsConstructor
public class SyllabusController {
  private final SyllabusManagementService service;
  private final CurrentUserService currentUserService;

  @GetMapping("/viewer/mappings")
  public ApiResponseDto<?> viewerMappings() {
    return service.viewerMappings();
  }

  @GetMapping("/youtube/lookup")
  @RequiresAnyPermission({"ADD_SYLLABUS", "EDIT_SYLLABUS"})
  public ApiResponseDto<?> youtube(
      @RequestParam(required = false) String url,
      @RequestParam(name = "video_id", required = false) String videoId) {
    return service.youtube(url, videoId);
  }

  @GetMapping("/mappings")
  @RequiresAnyPermission({"MANAGE_SYLLABUS_MAPPING", "VIEW_SYLLABUS"})
  public ApiResponseDto<?> mappings(@jakarta.validation.Valid @ModelAttribute SyllabusMappingListQueryDto q) {
    if (q.getAcademicYearId() == null) q.setAcademicYearId(currentUserService.academicYearId());
    return service.mappings(q);
  }

  @PostMapping("/mappings")
  @ResponseStatus(HttpStatus.CREATED)
  @RequiresAnyPermission({"MANAGE_SYLLABUS_MAPPING"})
  public ApiResponseDto<?> createMappings(@org.springframework.validation.annotation.Validated(SyllabusRequestDto.MappingCreate.class) @RequestBody SyllabusRequestDto b) {
    if (b.getAcademicYearId() == null) b.setAcademicYearId(currentUserService.academicYearId());
    return service.createMapping(b);
  }

  @GetMapping("/mappings/options")
  @RequiresAnyPermission({"MANAGE_SYLLABUS_MAPPING"})
  public ApiResponseDto<?> mappingOptions(
      @RequestParam(name = "academic_year_id", required = false) Integer academicYearId) {
    if (academicYearId == null) academicYearId = currentUserService.academicYearId();
    return service.mappingOptions(academicYearId);
  }

  @GetMapping("/mappings/{mappingId}")
  @RequiresAnyPermission({"MANAGE_SYLLABUS_MAPPING", "VIEW_SYLLABUS"})
  public ApiResponseDto<?> mapping(@PathVariable Integer mappingId) {
    return service.getMapping(mappingId);
  }

  @PutMapping("/mappings/{mappingId}")
  @RequiresAnyPermission({"MANAGE_SYLLABUS_MAPPING"})
  public ApiResponseDto<?> updateMapping(
      @PathVariable Integer mappingId, @jakarta.validation.Valid @RequestBody SyllabusRequestDto b) {
    return service.updateMapping(mappingId, b);
  }

  @PostMapping("/mappings/{mappingId}/retire")
  @RequiresAnyPermission({"MANAGE_SYLLABUS_MAPPING"})
  public ApiResponseDto<?> retireMapping(
      @PathVariable Integer mappingId,
      @RequestParam(name = "confirm", defaultValue = "false") boolean confirm) {
    return service.retireMapping(mappingId, confirm);
  }

  @PostMapping("/class-courses")
  @ResponseStatus(HttpStatus.CREATED)
  @RequiresAnyPermission({"MANAGE_SYLLABUS_MAPPING"})
  public ApiResponseDto<?> addCourse(@org.springframework.validation.annotation.Validated(SyllabusRequestDto.CourseCreate.class) @RequestBody SyllabusRequestDto b) {
    if (b.getAcademicYearId() == null) b.setAcademicYearId(currentUserService.academicYearId());
    return service.addCourse(b);
  }

  @DeleteMapping("/class-courses/{linkId}")
  @RequiresAnyPermission({"MANAGE_SYLLABUS_MAPPING"})
  public ApiResponseDto<?> removeCourse(@PathVariable Integer linkId) {
    return service.removeCourse(linkId);
  }

  @PostMapping("/courses/rename")
  @RequiresAnyPermission({"EDIT_SYLLABUS"})
  public ApiResponseDto<?> renameCourse(@org.springframework.validation.annotation.Validated(SyllabusRequestDto.RenameCourse.class) @RequestBody SyllabusRequestDto b) {
    return service.renameCourse(b);
  }

  @PostMapping("/carry-forward/preview")
  @RequiresAnyPermission({"MANAGE_SYLLABUS_MAPPING"})
  public ApiResponseDto<?> carryPreview(@org.springframework.validation.annotation.Validated(SyllabusRequestDto.CarryForward.class) @RequestBody SyllabusRequestDto b) {
    return service.carryForward(b, false);
  }

  @PostMapping("/carry-forward")
  @RequiresAnyPermission({"MANAGE_SYLLABUS_MAPPING"})
  public ApiResponseDto<?> carryCommit(@org.springframework.validation.annotation.Validated(SyllabusRequestDto.CarryForward.class) @RequestBody SyllabusRequestDto b) {
    return service.carryForward(b, true);
  }

  @GetMapping(value = {"", "/", "/list"}, produces = org.springframework.http.MediaType.APPLICATION_JSON_VALUE)
  @RequiresAnyPermission({
    "VIEW_SYLLABUS",
    "ADD_SYLLABUS",
    "EDIT_SYLLABUS",
    "DELETE_SYLLABUS",
    "MANAGE_SYLLABUS_MAPPING"
  })
  public ApiResponseDto<?> list(
      @RequestParam(required = false) String search,
      @RequestParam(required = false) String status,
      @RequestParam(name = "class_name", required = false) String className,
      @RequestParam(defaultValue = "1") int page,
      @RequestParam(defaultValue = "20") int limit) {
    return service.list(search, status, className, page, limit);
  }

  @PostMapping({"", "/", "/create"})
  @ResponseStatus(HttpStatus.CREATED)
  @RequiresAnyPermission({"ADD_SYLLABUS"})
  public ApiResponseDto<?> create(@org.springframework.validation.annotation.Validated(SyllabusRequestDto.SyllabusCreate.class) @RequestBody SyllabusRequestDto b) {
    return service.create(b);
  }

  @GetMapping("/{id}")
  @RequiresAnyPermission({
    "VIEW_SYLLABUS",
    "ADD_SYLLABUS",
    "EDIT_SYLLABUS",
    "DELETE_SYLLABUS",
    "MANAGE_SYLLABUS_MAPPING"
  })
  public ApiResponseDto<?> get(@PathVariable Integer id) {
    return service.get(id);
  }

  @PutMapping("/{id}")
  @RequiresAnyPermission({"EDIT_SYLLABUS"})
  public ApiResponseDto<?> update(@PathVariable Integer id, @jakarta.validation.Valid @RequestBody SyllabusRequestDto b) {
    return service.update(id, b);
  }

  @PostMapping("/{id}/archive")
  @RequiresAnyPermission({"DELETE_SYLLABUS", "EDIT_SYLLABUS"})
  public ApiResponseDto<?> archive(@PathVariable Integer id) {
    return service.archive(id, true);
  }

  @PostMapping("/{id}/restore")
  @RequiresAnyPermission({"DELETE_SYLLABUS", "EDIT_SYLLABUS"})
  public ApiResponseDto<?> restore(@PathVariable Integer id) {
    return service.archive(id, false);
  }

  @GetMapping("/{id}/tree")
  public ApiResponseDto<?> tree(
      @PathVariable Integer id,
      @RequestParam(name = "mapping_id", required = false) Integer mappingId) {
    return service.tree(id, mappingId);
  }

  @GetMapping("/{id}/usage")
  @RequiresAnyPermission({"VIEW_SYLLABUS", "ADD_SYLLABUS", "EDIT_SYLLABUS", "DELETE_SYLLABUS"})
  public ApiResponseDto<?> usage(@PathVariable Integer id) {
    return service.usage(id);
  }

  @GetMapping("/{id}/dependencies")
  @RequiresAnyPermission({"VIEW_SYLLABUS", "ADD_SYLLABUS", "EDIT_SYLLABUS", "DELETE_SYLLABUS"})
  public ApiResponseDto<?> dependencies(
      @PathVariable Integer id, @jakarta.validation.Valid @ModelAttribute SyllabusDependenciesQueryDto query) {
    return service.dependencies(id, query);
  }

  @GetMapping("/{id}/records/{kind}/{recordId}")
  @RequiresAnyPermission({"VIEW_SYLLABUS", "ADD_SYLLABUS", "EDIT_SYLLABUS", "DELETE_SYLLABUS"})
  public ApiResponseDto<?> record(
      @PathVariable Integer id, @PathVariable String kind, @PathVariable Integer recordId) {
    return service.record(id, kind, recordId);
  }

  @PostMapping("/{id}/items")
  @ResponseStatus(HttpStatus.CREATED)
  @RequiresAnyPermission({"ADD_SYLLABUS", "EDIT_SYLLABUS"})
  public ApiResponseDto<?> addItem(@PathVariable Integer id, @org.springframework.validation.annotation.Validated(SyllabusRequestDto.ItemCreate.class) @RequestBody SyllabusRequestDto b) {
    return service.addItem(id, b);
  }

  @PutMapping("/{id}/items/{itemId}")
  @RequiresAnyPermission({"EDIT_SYLLABUS"})
  public ApiResponseDto<?> editItem(
      @PathVariable Integer id, @PathVariable Integer itemId, @jakarta.validation.Valid @RequestBody SyllabusRequestDto b) {
    return service.editItem(id, itemId, b);
  }

  @DeleteMapping("/{id}/items/{itemId}")
  @RequiresAnyPermission({"DELETE_SYLLABUS", "EDIT_SYLLABUS"})
  public ApiResponseDto<?> deleteItem(@PathVariable Integer id, @PathVariable Integer itemId) {
    return service.deleteItem(id, itemId);
  }

  @PostMapping("/{id}/items/reorder")
  @RequiresAnyPermission({"EDIT_SYLLABUS"})
  public ApiResponseDto<?> reorderItems(
      @PathVariable Integer id, @org.springframework.validation.annotation.Validated(SyllabusRequestDto.Reorder.class) @RequestBody SyllabusRequestDto b) {
    return service.reorderItems(id, b);
  }

  @PostMapping("/{id}/items/{itemId}/move")
  @RequiresAnyPermission({"EDIT_SYLLABUS"})
  public ApiResponseDto<?> moveItem(
      @PathVariable Integer id, @PathVariable Integer itemId, @jakarta.validation.Valid @RequestBody SyllabusRequestDto b) {
    return service.moveItem(id, itemId, b);
  }

  @PostMapping("/{id}/items/{itemId}/lock")
  public ApiResponseDto<?> lock(
      @PathVariable Integer id, @PathVariable Integer itemId, @org.springframework.validation.annotation.Validated(SyllabusRequestDto.Lock.class) @RequestBody SyllabusRequestDto b) {
    return service.setLock(id, itemId, b);
  }

  @GetMapping("/{id}/items/{itemId}/blocks")
  public ApiResponseDto<?> blocks(
      @PathVariable Integer id,
      @PathVariable Integer itemId,
      @RequestParam(name = "mapping_id", required = false) Integer mappingId) {
    return service.blocks(id, itemId, mappingId);
  }

  @GetMapping("/{id}/blocks/{blockId}/file")
  public ResponseEntity<Resource> blockFile(
      @PathVariable Integer id,
      @PathVariable Integer blockId,
      @RequestParam(name = "mapping_id", required = false) Integer mappingId) {
    return service.file(id, blockId, mappingId);
  }

  @PostMapping("/{id}/blocks")
  @ResponseStatus(HttpStatus.CREATED)
  @RequiresAnyPermission({"ADD_SYLLABUS", "EDIT_SYLLABUS"})
  public ApiResponseDto<?> addBlock(@PathVariable Integer id, @org.springframework.validation.annotation.Validated(SyllabusRequestDto.BlockCreate.class) @RequestBody SyllabusRequestDto b) {
    return service.addBlock(id, b);
  }

  @PostMapping("/{id}/blocks/attachment")
  @ResponseStatus(HttpStatus.CREATED)
  @RequiresAnyPermission({"ADD_SYLLABUS", "EDIT_SYLLABUS"})
  public ApiResponseDto<?> uploadBlock(
      @PathVariable Integer id,
      @RequestPart("file") MultipartFile file,
      @jakarta.validation.Valid @ModelAttribute SyllabusUploadBlockQueryDto q) {
    return service.uploadBlock(id, file, q);
  }

  @PostMapping("/{id}/import")
  @RequiresAnyPermission({"ADD_SYLLABUS", "EDIT_SYLLABUS"})
  public ApiResponseDto<?> importOutline(
      @PathVariable Integer id, @RequestPart("file") MultipartFile file) {
    return service.importOutline(id, file);
  }

  @PutMapping("/{id}/blocks/{blockId}")
  @RequiresAnyPermission({"EDIT_SYLLABUS"})
  public ApiResponseDto<?> editBlock(
      @PathVariable Integer id, @PathVariable Integer blockId, @jakarta.validation.Valid @RequestBody SyllabusRequestDto b) {
    return service.editBlock(id, blockId, b);
  }

  @DeleteMapping("/{id}/blocks/{blockId}")
  @RequiresAnyPermission({"DELETE_SYLLABUS", "EDIT_SYLLABUS"})
  public ApiResponseDto<?> deleteBlock(@PathVariable Integer id, @PathVariable Integer blockId) {
    return service.deleteBlock(id, blockId);
  }

  @PostMapping("/{id}/blocks/reorder")
  @RequiresAnyPermission({"EDIT_SYLLABUS"})
  public ApiResponseDto<?> reorderBlocks(
      @PathVariable Integer id, @org.springframework.validation.annotation.Validated(SyllabusRequestDto.Reorder.class) @RequestBody SyllabusRequestDto b) {
    return service.reorderBlocks(id, b);
  }
}
