package com.ellifo.backend.service;

import static com.ellifo.backend.exception.ApiErrors.*;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.*;
import com.ellifo.backend.entity.*;
import com.ellifo.backend.repository.*;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class FeeService {
  private final CurrentUserService current;
  private final EntityManager entityManager;
  private final StudentRepository students;
  private final AcademicYearRepository years;
  private final FeeStructureRepository structures;
  private final StudentFeeRepository fees;
  private final FeePaymentRepository payments;
  private final FeeReceiptService feeReceipts;

  private Integer currentOrganizationId() {
    return current.organizationId();
  }

  private <T> ApiResponseDto<T> successResponse(T x) {
    return ApiResponseDto.success(x);
  }



  private FeeStructure structure(Integer id) {
    return structures
        .findByIdAndOrganization_Id(id, currentOrganizationId())
        .orElseThrow(() -> notFoundException("Fee structure not found"));
  }

  private StudentFee fee(Integer id) {
    return fees.findByIdAndOrganization_Id(id, currentOrganizationId())
        .orElseThrow(() -> notFoundException("Student fee not found"));
  }

  private FeePayment requirePayment(Integer id) {
    return payments
        .findByIdAndOrganization_Id(id, currentOrganizationId())
        .orElseThrow(() -> notFoundException("Payment not found"));
  }


  public void assertStudentAccess(
      org.springframework.security.core.Authentication auth, Integer studentId) {
    String role = current.role();
    if (!"STUDENT".equals(role) && !"PARENT".equals(role)) return;
    Student s =
        students
            .findByIdAndOrganization_Id(studentId, currentOrganizationId())
            .orElseThrow(() -> notFoundException("Student not found"));
    User u = current.requireUser(Integer.valueOf(auth.getName()));
    boolean allowed =
        "STUDENT".equals(role)
            ? s.getEmail() != null && s.getEmail().equalsIgnoreCase(u.getEmail())
            : same(s.getParentEmail(), u.getEmail())
                || same(s.getFatherEmail(), u.getEmail())
                || same(s.getMotherEmail(), u.getEmail())
                || samePhone(s.getParentPhone(), u.getPhone())
                || samePhone(s.getFatherPhone(), u.getPhone())
                || samePhone(s.getMotherPhone(), u.getPhone());
    if (!allowed)
      throw new org.springframework.security.access.AccessDeniedException(
          "Not allowed to view this student's fees");
  }

  public void assertStudentFeeAccess(
      org.springframework.security.core.Authentication a, Integer id) {
    assertStudentAccess(a, fee(id).getStudent().getId());
  }

  public void assertPaymentAccess(org.springframework.security.core.Authentication a, Integer id) {
    assertStudentAccess(a, requirePayment(id).getStudentFee().getStudent().getId());
  }

  private boolean same(String a, String b) {
    return a != null && b != null && a.trim().equalsIgnoreCase(b.trim());
  }

  private boolean samePhone(String a, String b) {
    if (a == null || b == null) return false;
    String x = a.replaceAll("\\D", ""), y = b.replaceAll("\\D", "");
    return x.length() >= 10
        && y.length() >= 10
        && x.substring(x.length() - 10).equals(y.substring(y.length() - 10));
  }

  private Map<String, Object> toResponse(FeeStructure f) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", f.getId());
    m.put("organization_id", currentOrganizationId());
    m.put("fee_name", f.getFeeName());
    m.put("amount", f.getAmount());
    m.put("rule", f.getRule());
    m.put("is_active", f.getActive());
    m.put("created_at", f.getCreatedAt());
    m.put("updated_at", f.getUpdatedAt());
    return m;
  }

  private Map<String, Object> toResponse(StudentFee f) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", f.getId());
    m.put("organization_id", currentOrganizationId());
    m.put("student_id", f.getStudent().getId());
    m.put("student_name", f.getStudent().getFirstName() + " " + f.getStudent().getLastName());
    m.put("fee_structure_id", f.getFeeStructure().getId());
    m.put("fee_name", f.getFeeStructure().getFeeName());
    m.put("academic_year_id", f.getAcademicYear().getId());
    m.put("installment_name", f.getInstallmentName());
    m.put("total_amount", f.getTotalAmount().toPlainString());
    m.put(
        "custom_amount", f.getCustomAmount() == null ? null : f.getCustomAmount().toPlainString());
    m.put("paid_amount", f.getPaidAmount().toPlainString());
    m.put("balance_amount", f.getBalanceAmount().toPlainString());
    m.put("start_date", f.getStartDate());
    m.put("due_date", f.getDueDate());
    m.put("status", f.getStatus().name());
    m.put("remarks", f.getRemarks());
    return m;
  }

  private Map<String, Object> toResponse(FeePayment p) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", p.getId());
    m.put("student_fee_id", p.getStudentFee().getId());
    m.put("student_id", p.getStudentFee().getStudent().getId());
    m.put("amount", p.getAmount().toPlainString());
    m.put("payment_date", p.getPaymentDate());
    m.put("payment_mode", p.getPaymentMode().name());
    m.put("receipt_number", p.getReceiptNumber());
    m.put("receipt_pdf_url", p.getReceiptPdfUrl());
    m.put("transaction_reference", p.getTransactionReference());
    m.put("notes", p.getNotes());
    m.put("created_at", p.getCreatedAt());
    return m;
  }

  @Transactional
  public ApiResponseDto<?> createStructure(FeeStructureRequestDto b) {
    FeeStructure f = new FeeStructure();
    f.setOrganization(entityManager.getReference(Organization.class, currentOrganizationId()));
    f.setFeeName(b.getFeeName());
    f.setAmount(b.getAmount());
    f.setRule(b.getRule());
    f.setActive(b.getActive() == null || b.getActive());
    return successResponse(toResponse(structures.save(f)));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> structures() {
    var rows = structures.findAllByOrganization_Id(currentOrganizationId()).stream().map(this::toResponse).toList();
    return ApiResponseDto.success(rows).withExtra("total", rows.size());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> structureById(Integer id) {
    return successResponse(toResponse(structure(id)));
  }

  @Transactional
  public ApiResponseDto<?> updateStructure(Integer id, FeeStructureRequestDto b) {
    FeeStructure f = structure(id);
    if (b.getFeeName() != null) f.setFeeName(b.getFeeName());
    if (b.getAmount() != null) f.setAmount(b.getAmount());
    if (b.getRule() != null) f.setRule(b.getRule());
    if (b.getActive() != null) f.setActive(b.getActive());
    return successResponse(toResponse(structures.save(f)));
  }

  @Transactional
  public ApiResponseDto<?> deleteStructure(Integer id) {
    FeeStructure f = structure(id);
    if (fees.existsByOrganization_IdAndFeeStructure_Id(currentOrganizationId(), id))
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Fee structure has assigned fee records");
    structures.delete(f);
    return ApiResponseDto.success("Fee structure deleted successfully", null);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> byStandard(Integer standardId) {
    var year = years.findFirstByOrganization_IdAndCurrentTrueAndActiveTrue(currentOrganizationId()).orElse(null);
    if (year == null) return successResponse(List.of());
    Set<Integer> ids = new HashSet<>();
    return successResponse(
        structures.findAllByOrganization_Id(currentOrganizationId()).stream()
            .filter(f -> Boolean.TRUE.equals(f.getActive()))
            .map(this::toResponse)
            .toList());
  }

  @Transactional
  public ApiResponseDto<?> assign(Integer studentId, FeeAssignmentRequestDto b) {
    return successResponse(assignOne(studentId, b));
  }

  private Map<String, Object> assignOne(Integer studentId, FeeAssignmentRequestDto b) {
    Integer o = currentOrganizationId();
    Student s =
        students
            .findByIdAndOrganization_Id(studentId, o)
            .orElseThrow(() -> notFoundException("Student not found"));
    Integer yid = b.getAcademicYearId();
    AcademicYear y = years.findByIdAndOrganization_Id(yid, o)
            .orElseThrow(() -> badRequestException("Academic year not found"));
    Integer sid = b.getFeeStructureId();
    FeeStructure fs = structure(sid);
    BigDecimal amount = b.getAmount() == null ? fs.getAmount() : b.getAmount();
    StudentFee f = new StudentFee();
    f.setOrganization(s.getOrganization());
    f.setStudent(s);
    f.setAcademicYear(y);
    f.setFeeStructure(fs);
    f.setTotalAmount(amount);
    f.setCustomAmount(b.getCustomAmount());
    f.setPaidAmount(BigDecimal.ZERO);
    f.setBalanceAmount(amount);
    f.setStartDate(b.getStartDate() == null ? LocalDate.now() : b.getStartDate());
    f.setDueDate(b.getDueDate() == null ? f.getStartDate().plusDays(30) : b.getDueDate());
    f.setInstallmentName(b.getInstallmentName());
    f.setRemarks(b.getRemarks());
    return toResponse(fees.save(f));
  }

  @Transactional
  public ApiResponseDto<?> bulkAssign(BulkFeeAssignmentRequestDto b) {
    List<Integer> ids = b.getStudentIds();
    Integer orgId = currentOrganizationId();
    List<Student> studentRows = students.findAllByOrganization_IdAndIdIn(orgId, ids.stream().distinct().toList());
    if (studentRows.size() != ids.stream().distinct().count()) throw notFoundException("Student not found");
    AcademicYear year = years.findByIdAndOrganization_Id(b.getAcademicYearId(), orgId)
        .orElseThrow(() -> badRequestException("Academic year not found"));
    FeeStructure feeStructure = structure(b.getFeeStructureId());
    BigDecimal amount = b.getAmount() == null ? feeStructure.getAmount() : b.getAmount();
    List<StudentFee> pending = studentRows.stream().map(student -> {
      StudentFee fee = new StudentFee();
      fee.setOrganization(student.getOrganization()); fee.setStudent(student); fee.setAcademicYear(year);
      fee.setFeeStructure(feeStructure); fee.setTotalAmount(amount); fee.setCustomAmount(b.getCustomAmount());
      fee.setPaidAmount(BigDecimal.ZERO); fee.setBalanceAmount(amount);
      fee.setStartDate(b.getStartDate() == null ? LocalDate.now() : b.getStartDate());
      fee.setDueDate(b.getDueDate() == null ? fee.getStartDate().plusDays(30) : b.getDueDate());
      fee.setInstallmentName(b.getInstallmentName()); fee.setRemarks(b.getRemarks());
      return fee;
    }).toList();
    List<Map<String, Object>> out = fees.saveAll(pending).stream().map(this::toResponse).toList();
    return ApiResponseDto.success("Fee records assigned successfully", out)
        .withExtra("alreadyAssigned", List.of());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> studentFees(Integer id, Integer academicYear) {
    Student s =
        students.findByIdAndOrganization_Id(id, currentOrganizationId()).orElseThrow(() -> notFoundException("Student not found"));
    return successResponse(
        (academicYear == null
                ? fees.findAllByOrganization_IdAndStudent_Id(currentOrganizationId(), id)
                : fees.findAllByOrganization_IdAndStudent_IdAndAcademicYear_Id(currentOrganizationId(), id, academicYear))
            .stream().map(this::toResponse).toList());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> studentFee(Integer id) {
    return successResponse(toResponse(fee(id)));
  }

  @Transactional
  public ApiResponseDto<?> updateFee(Integer id, StudentFeeUpdateRequestDto b) {
    StudentFee f = fee(id);
    if (b.getAmount() != null) {
      f.setTotalAmount(b.getAmount());
      f.setBalanceAmount(f.getTotalAmount().subtract(f.getPaidAmount()));
    }
    if (b.getDueDate() != null) f.setDueDate(b.getDueDate());
    if (b.getRemarks() != null) f.setRemarks(b.getRemarks());
    return successResponse(toResponse(fees.save(f)));
  }

  @Transactional
  public ApiResponseDto<?> deleteFee(Integer id) {
    fees.delete(fee(id));
    return ApiResponseDto.success("Student fee deleted successfully", null);
  }

  @Transactional
  public ApiResponseDto<?> split(Integer id, FeeSplitRequestDto b) {
    StudentFee original = fee(id);
    if (original.getPaidAmount().signum() > 0)
      throw badRequestException("Cannot split a fee record that already has payments");
    List<FeeSplitItemRequestDto> splits = b.getSplits();
    BigDecimal total = BigDecimal.ZERO;
    for (FeeSplitItemRequestDto part : splits) total = total.add(part.getAmount());
    if (total.subtract(original.getTotalAmount()).abs().compareTo(new BigDecimal("0.01")) > 0)
      throw badRequestException("Split total must equal original fee amount");
    List<StudentFee> rows = new ArrayList<>();
    for (int i = 0; i < splits.size(); i++) {
      FeeSplitItemRequestDto part = splits.get(i);
      BigDecimal amount = part.getAmount();
      StudentFee f;
      if (i == 0) f = original;
      else {
        f = new StudentFee();
        f.setOrganization(original.getOrganization());
        f.setStudent(original.getStudent());
        f.setAcademicYear(original.getAcademicYear());
        f.setFeeStructure(original.getFeeStructure());
        f.setStartDate(original.getStartDate());
        f.setPaidAmount(BigDecimal.ZERO);
      }
      f.setInstallmentName(part.getName());
      f.setTotalAmount(amount);
      f.setBalanceAmount(amount);
      f.setDueDate(part.getDueDate() == null ? original.getDueDate() : part.getDueDate());
      f.setStatus(StudentFeeStatus.pending);
      rows.add(f);
    }
    return ApiResponseDto.success("Fee record split successfully", fees.saveAll(rows).stream().map(this::toResponse).toList());
  }

  @Transactional
  public ApiResponseDto<?> waive(FeeWaiveRequestDto b) {
    StudentFee f = fee(b.getStudentFeeId());
    BigDecimal amount = b.getAmount();
    if (amount.signum() <= 0 || amount.compareTo(f.getBalanceAmount()) > 0)
      throw badRequestException("Waive amount must be positive and no greater than the balance");
    f.setBalanceAmount(f.getBalanceAmount().subtract(amount));
    f.setStatus(
        f.getBalanceAmount().signum() == 0 ? StudentFeeStatus.waived : StudentFeeStatus.partial);
    f.setRemarks(
        (f.getRemarks() == null ? "" : f.getRemarks() + "; ") + "Waived: " + b.getReason());
    return successResponse(toResponse(fees.save(f)));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> pending(String mode) {
    List<StudentFee> rows = "overdue".equals(mode)
        ? fees.findAllByOrganization_IdAndBalanceAmountGreaterThanAndDueDateBefore(
            currentOrganizationId(), BigDecimal.ZERO, LocalDate.now())
        : fees.findAllByOrganization_IdAndBalanceAmountGreaterThan(currentOrganizationId(), BigDecimal.ZERO);
    return successResponse(rows.stream().map(this::toResponse).toList());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> collectionStudents(Integer academicYearId, String className) {
    List<StudentFee> rows = academicYearId == null
        ? fees.findAllByOrganization_Id(currentOrganizationId())
        : fees.findAllByOrganization_IdAndAcademicYear_Id(currentOrganizationId(), academicYearId);
    Map<Integer, Map<String, Object>> distinct = new LinkedHashMap<>();
    for (StudentFee fee : rows) {
      Student student = fee.getStudent();
      if (Boolean.FALSE.equals(student.getActive())) continue;
      if (className != null && !className.isBlank()
          && !className.equalsIgnoreCase(Objects.toString(student.getClassName(), ""))) continue;
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("id", student.getId());
      row.put("first_name", student.getFirstName());
      row.put("middle_name", student.getMiddleName());
      row.put("last_name", student.getLastName());
      row.put("class_name", student.getClassName());
      row.put("section", student.getSection());
      row.put("roll_number", student.getRollNumber());
      row.put("academic_year_id", fee.getAcademicYear().getId());
      distinct.putIfAbsent(student.getId(), row);
    }
    return successResponse(new ArrayList<>(distinct.values()));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> summary() {
    List<StudentFee> fs = fees.findAllByOrganization_Id(currentOrganizationId());
    BigDecimal
        due =
            fs.stream()
                .map(StudentFee::getTotalAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add),
        paid =
            fs.stream()
                .map(StudentFee::getPaidAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add),
        balance =
            fs.stream()
                .map(StudentFee::getBalanceAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    return successResponse(
        Map.of(
            "total_amount",
            due,
            "paid_amount",
            paid,
            "balance_amount",
            balance,
            "total_records",
            fs.size()));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> stats() {
    List<StudentFee> fs = fees.findAllByOrganization_Id(currentOrganizationId());
    List<FeePayment> ps = payments.findAllByOrganization_Id(currentOrganizationId());
    FeeTotals totals = feeTotals(fs);
    Map<String, Object> modes = new LinkedHashMap<>();
    paymentTotalsByMode(ps, modes);
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("overview", feeOverview(fs, totals));
    data.put("by_status", feeTotalsByStatus(fs));
    data.put("students", studentFeeCounts(fs));
    data.put("collection", feeCollectionSummary(ps, modes));
    return successResponse(data);
  }

  /** Calculates the billed, paid, outstanding, and overdue fee totals. */
  private FeeTotals feeTotals(List<StudentFee> studentFees) {
    BigDecimal billed = studentFees.stream()
        .map(StudentFee::getTotalAmount)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
    BigDecimal paid = studentFees.stream()
        .map(StudentFee::getPaidAmount)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
    BigDecimal balance = studentFees.stream()
        .map(StudentFee::getBalanceAmount)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
    BigDecimal overdue = studentFees.stream()
        .filter(fee -> fee.getBalanceAmount().signum() > 0 && fee.getDueDate().isBefore(LocalDate.now()))
        .map(StudentFee::getBalanceAmount)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
    return new FeeTotals(billed, paid, balance, overdue);
  }

  /** Groups fee counts and amounts by the persisted fee status. */
  private List<Map<String, Object>> feeTotalsByStatus(List<StudentFee> studentFees) {
    return Arrays.stream(StudentFeeStatus.values())
        .map(status -> {
          List<StudentFee> matchingFees = studentFees.stream()
              .filter(fee -> fee.getStatus() == status)
              .toList();
          return Map.<String, Object>of(
              "status", status.name(),
              "count", matchingFees.size(),
              "total_amount", matchingFees.stream().map(StudentFee::getTotalAmount)
                  .reduce(BigDecimal.ZERO, BigDecimal::add),
              "balance_amount", matchingFees.stream().map(StudentFee::getBalanceAmount)
                  .reduce(BigDecimal.ZERO, BigDecimal::add));
        })
        .filter(summary -> ((Integer) summary.get("count")) > 0)
        .toList();
  }

  /** Summarizes unique students with fees and unique students whose fees are fully paid. */
  private Map<String, Object> studentFeeCounts(List<StudentFee> studentFees) {
    long studentsWithFees = studentFees.stream()
        .map(fee -> fee.getStudent().getId())
        .distinct()
        .count();
    long fullyPaidStudents = studentFees.stream()
        .filter(fee -> fee.getStatus() == StudentFeeStatus.paid)
        .map(fee -> fee.getStudent().getId())
        .distinct()
        .count();
    return Map.of("total_with_fees", studentsWithFees, "fully_paid", fullyPaidStudents);
  }

  /** Adds each payment mode's transaction total to the supplied ordered result map. */
  private void paymentTotalsByMode(List<FeePayment> feePayments, Map<String, Object> modes) {
    for (PaymentMode mode : PaymentMode.values()) {
      List<FeePayment> matchingPayments = feePayments.stream()
          .filter(payment -> payment.getPaymentMode() == mode)
          .toList();
      if (!matchingPayments.isEmpty()) {
        modes.put(mode.name(), Map.of(
            "payment_mode", mode.name(),
            "total", matchingPayments.stream().map(FeePayment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add),
            "count", matchingPayments.size()));
      }
    }
  }

  /** Builds today's and this month's collection totals plus the mode breakdown. */
  private Map<String, Object> feeCollectionSummary(
      List<FeePayment> feePayments, Map<String, Object> totalsByMode) {
    LocalDate today = LocalDate.now();
    YearMonth currentMonth = YearMonth.now();
    BigDecimal collectedToday = feePayments.stream()
        .filter(payment -> payment.getPaymentDate().equals(today)
            && payment.getPaymentMode() != PaymentMode.waive_off)
        .map(FeePayment::getAmount)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
    BigDecimal collectedThisMonth = feePayments.stream()
        .filter(payment -> YearMonth.from(payment.getPaymentDate()).equals(currentMonth)
            && payment.getPaymentMode() != PaymentMode.waive_off)
        .map(FeePayment::getAmount)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
    return Map.of(
        "today", Map.of(
            "total", collectedToday,
            "transactions", feePayments.stream()
                .filter(payment -> payment.getPaymentDate().equals(today)).count()),
        "this_month", Map.of(
            "total", collectedThisMonth,
            "transactions", feePayments.stream()
                .filter(payment -> YearMonth.from(payment.getPaymentDate()).equals(currentMonth)).count()),
        "by_payment_mode", new ArrayList<>(totalsByMode.values()));
  }

  /** Assembles the top-level financial totals and collection rate. */
  private Map<String, Object> feeOverview(List<StudentFee> studentFees, FeeTotals totals) {
    long studentCount = studentFees.stream()
        .map(fee -> fee.getStudent().getId())
        .distinct()
        .count();
    Object collectionRate = totals.billed().signum() == 0
        ? 0
        : totals.paid().multiply(new BigDecimal("100"))
            .divide(totals.billed(), 2, java.math.RoundingMode.HALF_UP);
    return Map.of(
        "total_billed", totals.billed(),
        "total_collected", totals.paid(),
        "total_pending", totals.balance().subtract(totals.overdue()),
        "total_overdue", totals.overdue(),
        "total_waived", BigDecimal.ZERO,
        "total_balance", totals.balance(),
        "collection_rate", collectionRate,
        "total_records", studentFees.size(),
        "total_students", studentCount);
  }

  private record FeeTotals(
      BigDecimal billed, BigDecimal paid, BigDecimal balance, BigDecimal overdue) {}

  @Transactional
  public ApiResponseDto<?> collect(FeePaymentRequestDto b) {
    StudentFee f = fee(b.getStudentFeeId());
    BigDecimal amount = b.getAmount();
    if (amount.signum() <= 0 || amount.compareTo(f.getBalanceAmount()) > 0)
      throw badRequestException("Payment amount exceeds the balance or is invalid");
    FeePayment p = new FeePayment();
    p.setOrganization(f.getOrganization());
    p.setStudentFee(f);
    p.setAmount(amount);
    p.setPaymentDate(b.getPaymentDate() == null ? LocalDate.now() : b.getPaymentDate());
    p.setPaymentMode(b.getPaymentMode());
    p.setReceiptNumber("RCP-" + currentOrganizationId() + "-" + System.currentTimeMillis());
    p.setTransactionReference(b.getTransactionReference());
    p.setNotes(b.getNotes());
    f.setPaidAmount(f.getPaidAmount().add(amount));
    f.setBalanceAmount(f.getBalanceAmount().subtract(amount));
    f.setStatus(
        f.getBalanceAmount().signum() == 0 ? StudentFeeStatus.paid : StudentFeeStatus.partial);
    fees.save(f);
    p = payments.save(p);
    feeReceipts.ensureReceipt(p, true);
    return successResponse(toResponse(p));
  }

  @Transactional
  public ApiResponseDto<?> payment(Integer id) {
    FeePayment payment = requirePayment(id);
    feeReceipts.ensureReceipt(payment, false);
    return successResponse(toResponse(payment));
  }

  @Transactional
  public ApiResponseDto<?> paymentHistory(Integer feeId) {
    return successResponse(
        payments.findAllByOrganization_IdAndStudentFee_Id(currentOrganizationId(), feeId).stream()
            .map(payment -> {
              feeReceipts.ensureReceipt(payment, false);
              return toResponse(payment);
            }).toList());
  }

  @Transactional
  public ApiResponseDto<?> studentPaymentHistory(Integer student) {
    return successResponse(
        payments.findAllByOrganization_IdAndStudentFee_Student_Id(currentOrganizationId(), student).stream()
            .map(payment -> {
              feeReceipts.ensureReceipt(payment, false);
              return toResponse(payment);
            }).toList());
  }

  @Transactional
  public ApiResponseDto<?> updatePayment(Integer id, FeePaymentUpdateRequestDto b) {
    FeePayment p = requirePayment(id);
    if (b.getNotes() != null) p.setNotes(b.getNotes());
    if (b.getTransactionReference() != null) p.setTransactionReference(b.getTransactionReference());
    return successResponse(toResponse(payments.save(p)));
  }

  @Transactional
  public ApiResponseDto<?> deletePayment(Integer id) {
    FeePayment p = requirePayment(id);
    StudentFee f = p.getStudentFee();
    f.setPaidAmount(f.getPaidAmount().subtract(p.getAmount()));
    f.setBalanceAmount(f.getBalanceAmount().add(p.getAmount()));
    f.setStatus(
        f.getPaidAmount().signum() == 0 ? StudentFeeStatus.pending : StudentFeeStatus.partial);
    fees.save(f);
    payments.delete(p);
    return ApiResponseDto.success("Payment deleted successfully", null);
  }

  @Transactional
  public ApiResponseDto<?> receipt(Integer id) {
    FeePayment payment = requirePayment(id);
    feeReceipts.ensureReceipt(payment, false);
    return successResponse(toResponse(payment));
  }
}
