package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.security.RequiresAnyPermission;
import com.ellifo.backend.service.SyllabusManagementService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/syllabi")
@RequiredArgsConstructor
public class SyllabusController {
  private final SyllabusManagementService service;

  @GetMapping("/viewer/mappings")
  public ApiResponseDto<?> viewerMappings() {
    return service.viewerMappings();
  }

  @GetMapping("/youtube/lookup")
  @RequiresAnyPermission({"ADD_SYLLABUS", "EDIT_SYLLABUS"})
  public ApiResponseDto<?> youtube(@RequestParam Map<String, String> q) {
    return service.youtube(q);
  }

  @GetMapping("/mappings")
  @RequiresAnyPermission({"MANAGE_SYLLABUS_MAPPING", "VIEW_SYLLABUS"})
  public ApiResponseDto<?> mappings(@RequestParam Map<String, String> q) {
    return service.mappings(q);
  }

  @PostMapping("/mappings")
  @RequiresAnyPermission({"MANAGE_SYLLABUS_MAPPING"})
  public ApiResponseDto<?> createMappings(@RequestBody Map<String, Object> b) {
    return service.createMapping(b);
  }

  @GetMapping("/mappings/options")
  @RequiresAnyPermission({"MANAGE_SYLLABUS_MAPPING"})
  public ApiResponseDto<?> mappingOptions(@RequestParam Map<String, String> q) {
    return service.mappingOptions(q);
  }

  @GetMapping("/mappings/{mappingId}")
  @RequiresAnyPermission({"MANAGE_SYLLABUS_MAPPING", "VIEW_SYLLABUS"})
  public ApiResponseDto<?> mapping(@PathVariable Integer mappingId) {
    return service.getMapping(mappingId);
  }

  @PutMapping("/mappings/{mappingId}")
  @RequiresAnyPermission({"MANAGE_SYLLABUS_MAPPING"})
  public ApiResponseDto<?> updateMapping(
      @PathVariable Integer mappingId, @RequestBody Map<String, Object> b) {
    return service.updateMapping(mappingId, b);
  }

  @PostMapping("/mappings/{mappingId}/retire")
  @RequiresAnyPermission({"MANAGE_SYLLABUS_MAPPING"})
  public ApiResponseDto<?> retireMapping(@PathVariable Integer mappingId) {
    return service.retireMapping(mappingId);
  }

  @PostMapping("/class-courses")
  @RequiresAnyPermission({"MANAGE_SYLLABUS_MAPPING"})
  public ApiResponseDto<?> addCourse(@RequestBody Map<String, Object> b) {
    return service.addCourse(b);
  }

  @DeleteMapping("/class-courses/{linkId}")
  @RequiresAnyPermission({"MANAGE_SYLLABUS_MAPPING"})
  public ApiResponseDto<?> removeCourse(@PathVariable Integer linkId) {
    return service.removeCourse(linkId);
  }

  @PostMapping("/courses/rename")
  @RequiresAnyPermission({"EDIT_SYLLABUS"})
  public ApiResponseDto<?> renameCourse(@RequestBody Map<String, Object> b) {
    return service.renameCourse(b);
  }

  @PostMapping("/carry-forward/preview")
  @RequiresAnyPermission({"MANAGE_SYLLABUS_MAPPING"})
  public ApiResponseDto<?> carryPreview(@RequestBody Map<String, Object> b) {
    return service.carryForward(b, false);
  }

  @PostMapping("/carry-forward")
  @RequiresAnyPermission({"MANAGE_SYLLABUS_MAPPING"})
  public ApiResponseDto<?> carryCommit(@RequestBody Map<String, Object> b) {
    return service.carryForward(b, true);
  }

  @GetMapping
  @RequiresAnyPermission({
    "VIEW_SYLLABUS",
    "ADD_SYLLABUS",
    "EDIT_SYLLABUS",
    "DELETE_SYLLABUS",
    "MANAGE_SYLLABUS_MAPPING"
  })
  public ApiResponseDto<?> list(@RequestParam Map<String, String> q) {
    return service.list(q);
  }

  @PostMapping
  @RequiresAnyPermission({"ADD_SYLLABUS"})
  public ApiResponseDto<?> create(@RequestBody Map<String, Object> b) {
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
  public ApiResponseDto<?> update(@PathVariable Integer id, @RequestBody Map<String, Object> b) {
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
  public ApiResponseDto<?> tree(@PathVariable Integer id, @RequestParam Map<String, String> q) {
    return service.tree(id, q);
  }

  @GetMapping("/{id}/usage")
  @RequiresAnyPermission({"VIEW_SYLLABUS", "ADD_SYLLABUS", "EDIT_SYLLABUS", "DELETE_SYLLABUS"})
  public ApiResponseDto<?> usage(@PathVariable Integer id) {
    return service.usage(id);
  }

  @GetMapping("/{id}/dependencies")
  @RequiresAnyPermission({"VIEW_SYLLABUS", "ADD_SYLLABUS", "EDIT_SYLLABUS", "DELETE_SYLLABUS"})
  public ApiResponseDto<?> dependencies(
      @PathVariable Integer id, @RequestParam Map<String, String> q) {
    return service.dependencies(id, q);
  }

  @GetMapping("/{id}/records/{kind}/{recordId}")
  @RequiresAnyPermission({"VIEW_SYLLABUS", "ADD_SYLLABUS", "EDIT_SYLLABUS", "DELETE_SYLLABUS"})
  public ApiResponseDto<?> record(
      @PathVariable Integer id, @PathVariable String kind, @PathVariable Integer recordId) {
    return service.record(id, kind, recordId);
  }

  @PostMapping("/{id}/items")
  @RequiresAnyPermission({"ADD_SYLLABUS", "EDIT_SYLLABUS"})
  public ApiResponseDto<?> addItem(@PathVariable Integer id, @RequestBody Map<String, Object> b) {
    return service.addItem(id, b);
  }

  @PutMapping("/{id}/items/{itemId}")
  @RequiresAnyPermission({"EDIT_SYLLABUS"})
  public ApiResponseDto<?> editItem(
      @PathVariable Integer id, @PathVariable Integer itemId, @RequestBody Map<String, Object> b) {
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
      @PathVariable Integer id, @RequestBody Map<String, Object> b) {
    return service.reorderItems(id, b);
  }

  @PostMapping("/{id}/items/{itemId}/move")
  @RequiresAnyPermission({"EDIT_SYLLABUS"})
  public ApiResponseDto<?> moveItem(
      @PathVariable Integer id, @PathVariable Integer itemId, @RequestBody Map<String, Object> b) {
    return service.moveItem(id, itemId, b);
  }

  @PostMapping("/{id}/items/{itemId}/lock")
  public ApiResponseDto<?> lock(
      @PathVariable Integer id, @PathVariable Integer itemId, @RequestBody Map<String, Object> b) {
    return service.setLock(id, itemId, b);
  }

  @GetMapping("/{id}/items/{itemId}/blocks")
  public ApiResponseDto<?> blocks(
      @PathVariable Integer id, @PathVariable Integer itemId, @RequestParam Map<String, String> q) {
    return service.blocks(id, itemId, q);
  }

  @GetMapping("/{id}/blocks/{blockId}/file")
  public ResponseEntity<Resource> blockFile(
      @PathVariable Integer id,
      @PathVariable Integer blockId,
      @RequestParam Map<String, String> q) {
    return service.file(id, blockId, q);
  }

  @PostMapping("/{id}/blocks")
  @RequiresAnyPermission({"ADD_SYLLABUS", "EDIT_SYLLABUS"})
  public ApiResponseDto<?> addBlock(@PathVariable Integer id, @RequestBody Map<String, Object> b) {
    return service.addBlock(id, b);
  }

  @PostMapping("/{id}/blocks/attachment")
  @RequiresAnyPermission({"ADD_SYLLABUS", "EDIT_SYLLABUS"})
  public ApiResponseDto<?> uploadBlock(
      @PathVariable Integer id,
      @RequestPart("file") MultipartFile file,
      @RequestParam Map<String, String> q) {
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
      @PathVariable Integer id, @PathVariable Integer blockId, @RequestBody Map<String, Object> b) {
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
      @PathVariable Integer id, @RequestBody Map<String, Object> b) {
    return service.reorderBlocks(id, b);
  }
}
