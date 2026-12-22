package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.*;
import com.ellifo.backend.repository.*;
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
  private final OrganizationRepository organizations;
  private final StudentRepository students;
  private final AcademicYearRepository years;
  private final FeeStructureRepository structures;
  private final StudentFeeRepository fees;
  private final FeePaymentRepository payments;

  private Integer org() {
    return current.organizationId();
  }

  private <T> ApiResponseDto<T> ok(T x) {
    return ApiResponseDto.success(x);
  }

  private String text(Object x) {
    return x == null ? null : String.valueOf(x);
  }

  private BigDecimal money(Object x) {
    try {
      return new BigDecimal(String.valueOf(x));
    } catch (Exception e) {
      throw bad("A valid amount is required");
    }
  }

  private LocalDate date(Object x, LocalDate fallback) {
    try {
      return x == null ? fallback : LocalDate.parse(String.valueOf(x).substring(0, 10));
    } catch (Exception e) {
      throw bad("Invalid date");
    }
  }

  private ResponseStatusException bad(String s) {
    return new ResponseStatusException(HttpStatus.BAD_REQUEST, s);
  }

  private FeeStructure structure(Integer id) {
    return structures
        .findByIdAndOrganization_Id(id, org())
        .orElseThrow(() -> nf("Fee structure not found"));
  }

  private StudentFee fee(Integer id) {
    return fees.findByIdAndOrganization_Id(id, org())
        .orElseThrow(() -> nf("Student fee not found"));
  }

  private FeePayment requirePayment(Integer id) {
    return payments
        .findByIdAndOrganization_Id(id, org())
        .orElseThrow(() -> nf("Payment not found"));
  }

  private ResponseStatusException nf(String s) {
    return new ResponseStatusException(HttpStatus.NOT_FOUND, s);
  }

  public void assertStudentAccess(
      org.springframework.security.core.Authentication auth, Integer studentId) {
    String role = current.role();
    if (!"STUDENT".equals(role) && !"PARENT".equals(role)) return;
    Student s =
        students
            .findByIdAndOrganization_Id(studentId, org())
            .orElseThrow(() -> nf("Student not found"));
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

  private Map<String, Object> map(FeeStructure f) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", f.getId());
    m.put("organization_id", org());
    m.put("fee_name", f.getFeeName());
    m.put("amount", f.getAmount());
    m.put("rule", f.getRule());
    m.put("is_active", f.getActive());
    m.put("created_at", f.getCreatedAt());
    m.put("updated_at", f.getUpdatedAt());
    return m;
  }

  private Map<String, Object> map(StudentFee f) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", f.getId());
    m.put("organization_id", org());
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

  private Map<String, Object> map(FeePayment p) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", p.getId());
    m.put("student_fee_id", p.getStudentFee().getId());
    m.put("student_id", p.getStudentFee().getStudent().getId());
    m.put("amount", p.getAmount().toPlainString());
    m.put("payment_date", p.getPaymentDate());
    m.put("payment_mode", p.getPaymentMode().name());
    m.put("receipt_number", p.getReceiptNumber());
    m.put("transaction_reference", p.getTransactionReference());
    m.put("notes", p.getNotes());
    m.put("created_at", p.getCreatedAt());
    return m;
  }

  @Transactional
  public ApiResponseDto<?> createStructure(Map<String, Object> b) {
    FeeStructure f = new FeeStructure();
    f.setOrganization(
        organizations.findById(org()).orElseThrow(() -> nf("Organization not found")));
    f.setFeeName(Objects.requireNonNullElse(text(b.get("fee_name")), text(b.get("name"))));
    if (f.getFeeName() == null) throw bad("fee_name is required");
    f.setAmount(money(b.get("amount")));
    f.setRule(text(b.get("rule")));
    f.setActive(b.get("is_active") == null || Boolean.parseBoolean(text(b.get("is_active"))));
    return ok(map(structures.save(f)));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> structures() {
    var rows = structures.findAllByOrganization_Id(org()).stream().map(this::map).toList();
    return ApiResponseDto.success(rows).withExtra("total", rows.size());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> structureById(Integer id) {
    return ok(map(structure(id)));
  }

  @Transactional
  public ApiResponseDto<?> updateStructure(Integer id, Map<String, Object> b) {
    FeeStructure f = structure(id);
    if (b.containsKey("fee_name")) f.setFeeName(text(b.get("fee_name")));
    if (b.containsKey("amount")) f.setAmount(money(b.get("amount")));
    if (b.containsKey("rule")) f.setRule(text(b.get("rule")));
    if (b.containsKey("is_active")) f.setActive(Boolean.parseBoolean(text(b.get("is_active"))));
    return ok(map(structures.save(f)));
  }

  @Transactional
  public ApiResponseDto<?> deleteStructure(Integer id) {
    FeeStructure f = structure(id);
    if (!fees.findAllByOrganization_Id(org()).stream()
        .noneMatch(x -> x.getFeeStructure().getId().equals(id)))
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Fee structure has assigned fee records");
    structures.delete(f);
    return ApiResponseDto.success("Fee structure deleted successfully", null);
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> byStandard(Integer standardId) {
    var year = years.findFirstByOrganization_IdAndCurrentTrueAndActiveTrue(org()).orElse(null);
    if (year == null) return ok(List.of());
    Set<Integer> ids = new HashSet<>();
    return ok(
        structures.findAllByOrganization_Id(org()).stream()
            .filter(f -> Boolean.TRUE.equals(f.getActive()))
            .map(this::map)
            .toList());
  }

  @Transactional
  public ApiResponseDto<?> assign(Integer studentId, Map<String, Object> b) {
    return ok(assignOne(studentId, b));
  }

  private Map<String, Object> assignOne(Integer studentId, Map<String, Object> b) {
    Integer o = org();
    Student s =
        students
            .findByIdAndOrganization_Id(studentId, o)
            .orElseThrow(() -> nf("Student not found"));
    Integer yid =
        b.get("academic_year_id") == null ? null : Integer.valueOf(text(b.get("academic_year_id")));
    AcademicYear y =
        (yid == null
                ? years.findFirstByOrganization_IdAndCurrentTrueAndActiveTrue(o)
                : years.findByIdAndOrganization_Id(yid, o))
            .orElseThrow(() -> bad("Academic year not found"));
    Integer sid = Integer.valueOf(text(b.get("fee_structure_id")));
    FeeStructure fs = structure(sid);
    BigDecimal amount = b.get("amount") == null ? fs.getAmount() : money(b.get("amount"));
    StudentFee f = new StudentFee();
    f.setOrganization(s.getOrganization());
    f.setStudent(s);
    f.setAcademicYear(y);
    f.setFeeStructure(fs);
    f.setTotalAmount(amount);
    f.setCustomAmount(b.get("custom_amount") == null ? null : money(b.get("custom_amount")));
    f.setPaidAmount(BigDecimal.ZERO);
    f.setBalanceAmount(amount);
    f.setStartDate(date(b.get("start_date"), LocalDate.now()));
    f.setDueDate(date(b.get("due_date"), f.getStartDate().plusDays(30)));
    f.setInstallmentName(text(b.get("installment_name")));
    f.setRemarks(text(b.get("remarks")));
    return map(fees.save(f));
  }

  @Transactional
  public ApiResponseDto<?> bulkAssign(Map<String, Object> b) {
    if (!(b.get("studentIds") instanceof List<?> ids) || ids.isEmpty())
      throw bad("studentIds must be a non-empty array");
    List<Map<String, Object>> out = new ArrayList<>();
    for (Object id : ids) out.add(assignOne(Integer.valueOf(text(id)), b));
    return ApiResponseDto.success("Fee records assigned successfully", out)
        .withExtra("alreadyAssigned", List.of());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> studentFees(Integer id, Integer academicYear) {
    Student s =
        students.findByIdAndOrganization_Id(id, org()).orElseThrow(() -> nf("Student not found"));
    return ok(
        fees.findAllByOrganization_IdAndStudent_Id(org(), id).stream()
            .filter(f -> academicYear == null || f.getAcademicYear().getId().equals(academicYear))
            .map(this::map)
            .toList());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> studentFee(Integer id) {
    return ok(map(fee(id)));
  }

  @Transactional
  public ApiResponseDto<?> updateFee(Integer id, Map<String, Object> b) {
    StudentFee f = fee(id);
    if (b.containsKey("amount")) {
      f.setTotalAmount(money(b.get("amount")));
      f.setBalanceAmount(f.getTotalAmount().subtract(f.getPaidAmount()));
    }
    if (b.containsKey("due_date")) f.setDueDate(date(b.get("due_date"), f.getDueDate()));
    if (b.containsKey("remarks")) f.setRemarks(text(b.get("remarks")));
    return ok(map(fees.save(f)));
  }

  @Transactional
  public ApiResponseDto<?> deleteFee(Integer id) {
    fees.delete(fee(id));
    return ApiResponseDto.success("Student fee deleted successfully", null);
  }

  @Transactional
  public ApiResponseDto<?> split(Integer id, Map<String, Object> b) {
    StudentFee original = fee(id);
    if (original.getPaidAmount().signum() > 0)
      throw bad("Cannot split a fee record that already has payments");
    if (!(b.get("splits") instanceof List<?> splits) || splits.size() < 2)
      throw bad("splits must contain at least two installments");
    BigDecimal total = BigDecimal.ZERO;
    for (Object item : splits) {
      if (!(item instanceof Map<?, ?> m)) throw bad("Invalid installment");
      total = total.add(money(m.get("amount")));
    }
    if (total.subtract(original.getTotalAmount()).abs().compareTo(new BigDecimal("0.01")) > 0)
      throw bad("Split total must equal original fee amount");
    List<Map<String, Object>> rows = new ArrayList<>();
    for (int i = 0; i < splits.size(); i++) {
      Map<?, ?> part = (Map<?, ?>) splits.get(i);
      BigDecimal amount = money(part.get("amount"));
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
      f.setInstallmentName(text(part.get("name")));
      f.setTotalAmount(amount);
      f.setBalanceAmount(amount);
      f.setDueDate(date(part.get("due_date"), original.getDueDate()));
      f.setStatus(StudentFeeStatus.pending);
      rows.add(map(fees.save(f)));
    }
    return ApiResponseDto.success("Fee record split successfully", rows);
  }

  @Transactional
  public ApiResponseDto<?> waive(Map<String, Object> b) {
    StudentFee f = fee(Integer.valueOf(text(b.get("student_fee_id"))));
    BigDecimal amount = money(b.get("amount"));
    if (amount.signum() <= 0 || amount.compareTo(f.getBalanceAmount()) > 0)
      throw bad("Waive amount must be positive and no greater than the balance");
    f.setBalanceAmount(f.getBalanceAmount().subtract(amount));
    f.setStatus(
        f.getBalanceAmount().signum() == 0 ? StudentFeeStatus.waived : StudentFeeStatus.partial);
    f.setRemarks(
        (f.getRemarks() == null ? "" : f.getRemarks() + "; ") + "Waived: " + text(b.get("reason")));
    return ok(map(fees.save(f)));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> pending(String mode) {
    List<StudentFee> rows = fees.findAllByOrganization_Id(org());
    if ("overdue".equals(mode))
      rows =
          rows.stream()
              .filter(
                  f ->
                      f.getBalanceAmount().signum() > 0 && f.getDueDate().isBefore(LocalDate.now()))
              .toList();
    else rows = rows.stream().filter(f -> f.getBalanceAmount().signum() > 0).toList();
    return ok(rows.stream().map(this::map).toList());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> summary() {
    List<StudentFee> fs = fees.findAllByOrganization_Id(org());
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
    return ok(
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
    List<StudentFee> fs = fees.findAllByOrganization_Id(org());
    BigDecimal
        billed =
            fs.stream().map(StudentFee::getTotalAmount).reduce(BigDecimal.ZERO, BigDecimal::add),
        paid = fs.stream().map(StudentFee::getPaidAmount).reduce(BigDecimal.ZERO, BigDecimal::add),
        bal =
            fs.stream().map(StudentFee::getBalanceAmount).reduce(BigDecimal.ZERO, BigDecimal::add),
        over =
            fs.stream()
                .filter(
                    f ->
                        f.getBalanceAmount().signum() > 0
                            && f.getDueDate().isBefore(LocalDate.now()))
                .map(StudentFee::getBalanceAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    List<Map<String, Object>> by =
        Arrays.stream(StudentFeeStatus.values())
            .map(
                s -> {
                  var subset = fs.stream().filter(f -> f.getStatus() == s).toList();
                  return Map.<String, Object>of(
                      "status",
                      s.name(),
                      "count",
                      subset.size(),
                      "total_amount",
                      subset.stream()
                          .map(StudentFee::getTotalAmount)
                          .reduce(BigDecimal.ZERO, BigDecimal::add),
                      "balance_amount",
                      subset.stream()
                          .map(StudentFee::getBalanceAmount)
                          .reduce(BigDecimal.ZERO, BigDecimal::add));
                })
            .filter(x -> ((Integer) x.get("count")) > 0)
            .toList();
    List<FeePayment> ps = payments.findAllByOrganization_Id(org());
    BigDecimal today =
        ps.stream()
            .filter(
                p ->
                    p.getPaymentDate().equals(LocalDate.now())
                        && p.getPaymentMode() != PaymentMode.waive_off)
            .map(FeePayment::getAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    YearMonth ym = YearMonth.now();
    BigDecimal month =
        ps.stream()
            .filter(
                p ->
                    YearMonth.from(p.getPaymentDate()).equals(ym)
                        && p.getPaymentMode() != PaymentMode.waive_off)
            .map(FeePayment::getAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    Map<String, Object> modes = new LinkedHashMap<>();
    for (PaymentMode mode : PaymentMode.values()) {
      var list = ps.stream().filter(p -> p.getPaymentMode() == mode).toList();
      if (!list.isEmpty())
        modes.put(
            mode.name(),
            Map.of(
                "payment_mode",
                mode.name(),
                "total",
                list.stream().map(FeePayment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add),
                "count",
                list.size()));
    }
    Map<String, Object> overview =
        Map.of(
            "total_billed",
            billed,
            "total_collected",
            paid,
            "total_pending",
            bal.subtract(over),
            "total_overdue",
            over,
            "total_waived",
            BigDecimal.ZERO,
            "total_balance",
            bal,
            "collection_rate",
            billed.signum() == 0
                ? 0
                : paid.multiply(new BigDecimal("100"))
                    .divide(billed, 2, java.math.RoundingMode.HALF_UP),
            "total_records",
            fs.size(),
            "total_students",
            fs.stream().map(f -> f.getStudent().getId()).distinct().count());
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("overview", overview);
    data.put("by_status", by);
    data.put(
        "students",
        Map.of(
            "total_with_fees",
            fs.stream().map(f -> f.getStudent().getId()).distinct().count(),
            "fully_paid",
            fs.stream()
                .filter(f -> f.getStatus() == StudentFeeStatus.paid)
                .map(f -> f.getStudent().getId())
                .distinct()
                .count()));
    data.put(
        "collection",
        Map.of(
            "today",
            Map.of(
                "total",
                today,
                "transactions",
                ps.stream().filter(p -> p.getPaymentDate().equals(LocalDate.now())).count()),
            "this_month",
            Map.of(
                "total",
                month,
                "transactions",
                ps.stream().filter(p -> YearMonth.from(p.getPaymentDate()).equals(ym)).count()),
            "by_payment_mode",
            new ArrayList<>(modes.values())));
    return ok(data);
  }

  @Transactional
  public ApiResponseDto<?> collect(Map<String, Object> b) {
    StudentFee f = fee(Integer.valueOf(text(b.get("student_fee_id"))));
    BigDecimal amount = money(b.get("amount"));
    if (amount.signum() <= 0 || amount.compareTo(f.getBalanceAmount()) > 0)
      throw bad("Payment amount exceeds the balance or is invalid");
    FeePayment p = new FeePayment();
    p.setOrganization(f.getOrganization());
    p.setStudentFee(f);
    p.setAmount(amount);
    p.setPaymentDate(date(b.get("payment_date"), LocalDate.now()));
    try {
      p.setPaymentMode(PaymentMode.valueOf(text(b.get("payment_mode")).toLowerCase()));
    } catch (Exception e) {
      throw bad("Invalid payment_mode");
    }
    p.setReceiptNumber("RCP-" + org() + "-" + System.currentTimeMillis());
    p.setTransactionReference(text(b.get("transaction_reference")));
    p.setNotes(text(b.get("notes")));
    f.setPaidAmount(f.getPaidAmount().add(amount));
    f.setBalanceAmount(f.getBalanceAmount().subtract(amount));
    f.setStatus(
        f.getBalanceAmount().signum() == 0 ? StudentFeeStatus.paid : StudentFeeStatus.partial);
    fees.save(f);
    return ok(map(payments.save(p)));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> payment(Integer id) {
    return ok(map(requirePayment(id)));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> paymentHistory(Integer feeId) {
    return ok(
        payments.findAllByOrganization_Id(org()).stream()
            .filter(p -> p.getStudentFee().getId().equals(feeId))
            .map(this::map)
            .toList());
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> studentPaymentHistory(Integer student) {
    return ok(
        payments.findAllByOrganization_Id(org()).stream()
            .filter(p -> p.getStudentFee().getStudent().getId().equals(student))
            .map(this::map)
            .toList());
  }

  @Transactional
  public ApiResponseDto<?> updatePayment(Integer id, Map<String, Object> b) {
    FeePayment p = requirePayment(id);
    if (b.containsKey("notes")) p.setNotes(text(b.get("notes")));
    if (b.containsKey("transaction_reference"))
      p.setTransactionReference(text(b.get("transaction_reference")));
    return ok(map(payments.save(p)));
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

  @Transactional(readOnly = true)
  public ApiResponseDto<?> receipt(Integer id) {
    return ok(map(requirePayment(id)));
  }
}
