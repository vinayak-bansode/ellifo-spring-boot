package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.OnlineTestListQueryDto;
import com.ellifo.backend.dto.OnlineTestQuestionBankQueryDto;
import com.ellifo.backend.dto.OnlineTestQuestionBankItemDto;
import com.ellifo.backend.dto.OnlineTestResultsQueryDto;
import com.ellifo.backend.dto.OnlineTestRequestDto;
import com.ellifo.backend.dto.OnlineTestStatusRequestDto;
import com.ellifo.backend.security.RequiresAnyPermission;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.service.OnlineTestManagementService;
import java.util.Map;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/online-tests")
@RequiredArgsConstructor
public class OnlineTestController {
  private final OnlineTestManagementService service;

  @PostMapping({"", "/", "/create"})
  @ResponseStatus(HttpStatus.CREATED)
  @RequiresPermission("ADD_ONLINE_TEST")
  public ApiResponseDto<?> create(@org.springframework.validation.annotation.Validated(com.ellifo.backend.dto.ValidationGroups.Create.class) @RequestBody OnlineTestRequestDto body) {
    return service.create(body);
  }

  @GetMapping(value = {"", "/", "/list"}, produces = org.springframework.http.MediaType.APPLICATION_JSON_VALUE)
  @RequiresPermission("VIEW_ONLINE_TEST")
  public ApiResponseDto<?> list(@jakarta.validation.Valid @ModelAttribute OnlineTestListQueryDto query) {
    return service.list(query);
  }

  @GetMapping("/question-bank")
  @RequiresAnyPermission({"ADD_ONLINE_TEST", "EDIT_ONLINE_TEST"})
  public ApiResponseDto<List<OnlineTestQuestionBankItemDto>> bank(
      @RequestParam("subject_id") Integer subjectId,
      @RequestParam(required = false) String search,
      @RequestParam(name = "exclude_test_id", required = false) Integer excludeTestId) {
    OnlineTestQuestionBankQueryDto query = new OnlineTestQuestionBankQueryDto();
    query.setSubjectId(subjectId); query.setSearch(search); query.setExcludeTestId(excludeTestId);
    return service.questionBank(query);
  }

  @GetMapping("/{id}")
  @RequiresPermission("VIEW_ONLINE_TEST")
  public ApiResponseDto<?> get(@PathVariable Integer id) {
    return service.get(id);
  }

  @PutMapping("/{id}")
  @RequiresPermission("EDIT_ONLINE_TEST")
  public ApiResponseDto<?> update(@PathVariable Integer id, @jakarta.validation.Valid @RequestBody OnlineTestRequestDto body) {
    return service.update(id, body);
  }

  @PatchMapping("/{id}/status")
  @RequiresPermission("EDIT_ONLINE_TEST")
  public ApiResponseDto<?> status(@PathVariable Integer id, @jakarta.validation.Valid @RequestBody OnlineTestStatusRequestDto body) {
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
      @PathVariable Integer id, @jakarta.validation.Valid @ModelAttribute OnlineTestResultsQueryDto query) {
    return service.results(id, query);
  }
}
