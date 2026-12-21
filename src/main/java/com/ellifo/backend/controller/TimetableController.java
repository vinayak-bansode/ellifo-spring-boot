package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.security.RequiresAnyPermission;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.security.RequiresRole;
import com.ellifo.backend.service.TimetableService;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/timetables")
@RequiredArgsConstructor
public class TimetableController {
  private final TimetableService service;

  @GetMapping("/standard/{standardId}")
  public ApiResponseDto<List<Map<String, Object>>> byStandard(
      @PathVariable String standardId, @RequestParam Map<String, String> query) {
    return service.byStandard(standardId, query);
  }

  @GetMapping("/teacher/{teacherId}")
  @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
  public ApiResponseDto<List<Map<String, Object>>> byTeacher(
      @PathVariable String teacherId, @RequestParam Map<String, String> query) {
    return service.byTeacher(teacherId, query);
  }

  @GetMapping("/teacher-self")
  @RequiresRole({"ADMIN", "CO_ORDINATOR", "TEACHER"})
  public ApiResponseDto<List<Map<String, Object>>> self(@RequestParam Map<String, String> query) {
    return service.byTeacher(String.valueOf(service.currentTeacherId()), query);
  }

  @GetMapping("/student/{studentId}")
  public ApiResponseDto<List<Map<String, Object>>> byStudent(
      @PathVariable Integer studentId, @RequestParam(required = false) String date) {
    return service.byStudent(studentId, date);
  }

  @PostMapping("/upsert")
  @RequiresAnyPermission(
      value = {"ADD_TIMETABLE", "EDIT_TIMETABLE"},
      allowScoped = true)
  public ApiResponseDto<Map<String, Object>> upsert(@RequestBody Map<String, Object> body) {
    return service.upsert(body);
  }

  @PostMapping("/bulk-upsert")
  @RequiresAnyPermission(
      value = {"ADD_TIMETABLE", "EDIT_TIMETABLE"},
      allowScoped = true)
  public ApiResponseDto<List<Map<String, Object>>> bulk(@RequestBody Map<String, Object> body) {
    return service.bulk(body);
  }

  @PostMapping("/copy-week")
  @RequiresPermission(value = "ADD_TIMETABLE", allowScoped = true)
  public ApiResponseDto<Map<String, Object>> copyWeek(@RequestBody Map<String, Object> body) {
    return service.copyWeek(body);
  }

  @DeleteMapping("/{id}")
  @RequiresPermission(value = "DELETE_TIMETABLE", allowScoped = true)
  public ApiResponseDto<Map<String, Object>> delete(@PathVariable Integer id) {
    return service.delete(id);
  }
}
