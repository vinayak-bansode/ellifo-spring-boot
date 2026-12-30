package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.*;
import com.ellifo.backend.security.RequiresAnyPermission;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.service.FeeService;
import com.ellifo.backend.service.CurrentUserService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/fee")
@RequiredArgsConstructor
public class FeeController {
  private final FeeService service;
  private final CurrentUserService currentUserService;

  @GetMapping("/template")
  @RequiresPermission("CREATE_FEE")
  public org.springframework.http.ResponseEntity<byte[]> template() throws Exception {
    return sheet(true);
  }

  @GetMapping("/export")
  @RequiresPermission("VIEW_FEE")
  public org.springframework.http.ResponseEntity<byte[]> export() throws Exception {
    return sheet(false);
  }

  @PostMapping(
      value = "/import",
      consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
  @RequiresPermission("CREATE_FEE")
  public ApiResponseDto<?> importSheet(
      @RequestParam("file") org.springframework.web.multipart.MultipartFile file) throws Exception {
    if (file.isEmpty())
      throw new org.springframework.web.server.ResponseStatusException(
          org.springframework.http.HttpStatus.BAD_REQUEST, "Upload an Excel file");
    try (var wb = new org.apache.poi.xssf.usermodel.XSSFWorkbook(file.getInputStream())) {
      var rows = wb.getSheetAt(0);
      var result = new java.util.ArrayList<Object>();
      for (int i = 1; i <= rows.getLastRowNum(); i++) {
        var row = rows.getRow(i);
        if (row == null || row.getCell(0) == null) continue;
        FeeStructureRequestDto request = new FeeStructureRequestDto();
        request.setFeeName(row.getCell(0).getStringCellValue());
        request.setAmount(java.math.BigDecimal.valueOf(row.getCell(1).getNumericCellValue()));
        request.setRule(row.getCell(2) == null ? null : row.getCell(2).toString());
        result.add(service.createStructure(request).data());
      }
      return ApiResponseDto.success("Fee structures imported successfully", result);
    }
  }

  private org.springframework.http.ResponseEntity<byte[]> sheet(boolean template) throws Exception {
    try (var wb = new org.apache.poi.xssf.usermodel.XSSFWorkbook();
        var out = new java.io.ByteArrayOutputStream()) {
      var s = wb.createSheet("Fee Structures");
      var h = s.createRow(0);
      h.createCell(0).setCellValue("fee_name");
      h.createCell(1).setCellValue("amount");
      h.createCell(2).setCellValue("rule");
      if (!template) {
        var data = (java.util.List<java.util.Map<String, Object>>) service.structures().data();
        int i = 1;
        for (var f : data) {
          var r = s.createRow(i++);
          r.createCell(0).setCellValue(String.valueOf(f.get("fee_name")));
          r.createCell(1).setCellValue(((Number) f.get("amount")).doubleValue());
          r.createCell(2).setCellValue(f.get("rule") == null ? "" : String.valueOf(f.get("rule")));
        }
      }
      wb.write(out);
      return org.springframework.http.ResponseEntity.ok()
          .contentType(
              org.springframework.http.MediaType.parseMediaType(
                  "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
          .header(
              org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
              "attachment; filename=fee_structures.xlsx")
          .body(out.toByteArray());
    }
  }

  @PostMapping("/structure")
  @org.springframework.web.bind.annotation.ResponseStatus(
      org.springframework.http.HttpStatus.CREATED)
  @RequiresPermission("CREATE_FEE")
  public ApiResponseDto<?> createStructure(@org.springframework.validation.annotation.Validated(com.ellifo.backend.dto.ValidationGroups.Create.class) @RequestBody FeeStructureRequestDto b) {
    return service.createStructure(b);
  }

  @GetMapping("/structure")
  public ApiResponseDto<?> structures() {
    return service.structures();
  }

  @GetMapping("/structure/{id}")
  public ApiResponseDto<?> structure(@PathVariable Integer id) {
    return service.structureById(id);
  }

  @PutMapping("/structure/{id}")
  @RequiresPermission("EDIT_FEE")
  public ApiResponseDto<?> updateStructure(
      @PathVariable Integer id, @jakarta.validation.Valid @RequestBody FeeStructureRequestDto b) {
    return service.updateStructure(id, b);
  }

  @DeleteMapping("/structure/{id}")
  @RequiresPermission("DELETE_FEE")
  public ApiResponseDto<?> deleteStructure(@PathVariable Integer id) {
    return service.deleteStructure(id);
  }

  @GetMapping("/structure/standard/{standardId}")
  public ApiResponseDto<?> byStandard(@PathVariable Integer standardId) {
    return service.byStandard(standardId);
  }

  @PostMapping("/assign/student/{studentId}")
  @org.springframework.web.bind.annotation.ResponseStatus(
      org.springframework.http.HttpStatus.CREATED)
  @RequiresPermission("ASSIGN_FEE")
  public ApiResponseDto<?> assign(
      @PathVariable Integer studentId, @jakarta.validation.Valid @RequestBody FeeAssignmentRequestDto b) {
    if (b.getAcademicYearId() == null) b.setAcademicYearId(currentUserService.academicYearId());
    return service.assign(studentId, b);
  }

  @PostMapping("/assign/bulk")
  @org.springframework.web.bind.annotation.ResponseStatus(
      org.springframework.http.HttpStatus.CREATED)
  @RequiresPermission("ASSIGN_FEE")
  public ApiResponseDto<?> bulk(@jakarta.validation.Valid @RequestBody BulkFeeAssignmentRequestDto b) {
    if (b.getAcademicYearId() == null) b.setAcademicYearId(currentUserService.academicYearId());
    return service.bulkAssign(b);
  }

  @GetMapping("/student/{studentId}")
  public ApiResponseDto<?> studentFees(
      Authentication a,
      @PathVariable Integer studentId,
      @RequestParam(required = false) Integer academic_year_id) {
    service.assertStudentAccess(a, studentId);
    return service.studentFees(studentId, academic_year_id);
  }

  @GetMapping("/collection/students")
  @RequiresPermission("VIEW_FEE")
  public ApiResponseDto<?> collectionStudents(
      @RequestParam(required = false, name = "academic_year_id") Integer academicYearId,
      @RequestParam(required = false, name = "class_name") String className) {
    return service.collectionStudents(academicYearId, className);
  }

  @GetMapping("/student-fee/{id}")
  public ApiResponseDto<?> studentFee(Authentication a, @PathVariable Integer id) {
    service.assertStudentFeeAccess(a, id);
    return service.studentFee(id);
  }

  @PutMapping("/student-fee/{id}")
  @RequiresPermission("EDIT_FEE")
  public ApiResponseDto<?> updateFee(@PathVariable Integer id, @jakarta.validation.Valid @RequestBody StudentFeeUpdateRequestDto b) {
    return service.updateFee(id, b);
  }

  @PostMapping("/student-fee/{id}/split")
  @RequiresPermission("EDIT_FEE")
  public ApiResponseDto<?> split(@PathVariable Integer id, @jakarta.validation.Valid @RequestBody FeeSplitRequestDto b) {
    return service.split(id, b);
  }

  @DeleteMapping("/student-fee/{id}")
  @RequiresPermission("DELETE_FEE")
  public ApiResponseDto<?> deleteFee(@PathVariable Integer id) {
    return service.deleteFee(id);
  }

  @GetMapping("/pending")
  @RequiresPermission("VIEW_FEE")
  public ApiResponseDto<?> pending() {
    return service.pending(null);
  }

  @GetMapping("/summary")
  @RequiresPermission("VIEW_FEE")
  public ApiResponseDto<?> summary() {
    return service.summary();
  }

  @GetMapping("/stats")
  @RequiresPermission("VIEW_FEE")
  public ApiResponseDto<?> stats() {
    return service.stats();
  }

  @PostMapping("/waive-off")
  @RequiresAnyPermission({"COLLECT_FEE", "EDIT_FEE"})
  public ApiResponseDto<?> waive(@jakarta.validation.Valid @RequestBody FeeWaiveRequestDto b) {
    return service.waive(b);
  }

  @PostMapping("/payment")
  @org.springframework.web.bind.annotation.ResponseStatus(
      org.springframework.http.HttpStatus.CREATED)
  @RequiresPermission("COLLECT_FEE")
  public ApiResponseDto<?> collect(@org.springframework.validation.annotation.Validated(com.ellifo.backend.dto.ValidationGroups.Create.class) @RequestBody FeePaymentRequestDto b) {
    return service.collect(b);
  }

  @GetMapping("/payment/{id}")
  public ApiResponseDto<?> payment(Authentication a, @PathVariable Integer id) {
    service.assertPaymentAccess(a, id);
    return service.payment(id);
  }

  @PutMapping("/payment/{id}")
  @RequiresPermission("EDIT_FEE")
  public ApiResponseDto<?> updatePayment(
      @PathVariable Integer id, @jakarta.validation.Valid @RequestBody FeePaymentUpdateRequestDto b) {
    return service.updatePayment(id, b);
  }

  @DeleteMapping("/payment/{id}")
  @RequiresPermission("DELETE_FEE")
  public ApiResponseDto<?> deletePayment(@PathVariable Integer id) {
    return service.deletePayment(id);
  }

  @GetMapping("/payment-history/{studentFeeId}")
  public ApiResponseDto<?> history(Authentication a, @PathVariable Integer studentFeeId) {
    service.assertStudentFeeAccess(a, studentFeeId);
    return service.paymentHistory(studentFeeId);
  }

  @GetMapping("/student-payment-history/{studentId}")
  public ApiResponseDto<?> studentHistory(Authentication a, @PathVariable Integer studentId) {
    service.assertStudentAccess(a, studentId);
    return service.studentPaymentHistory(studentId);
  }

  @GetMapping("/receipt/{paymentId}")
  public ApiResponseDto<?> receipt(Authentication a, @PathVariable Integer paymentId) {
    service.assertPaymentAccess(a, paymentId);
    return service.receipt(paymentId);
  }

  @GetMapping("/overdue")
  @RequiresPermission("VIEW_FEE")
  public ApiResponseDto<?> overdue() {
    return service.pending("overdue");
  }
}
