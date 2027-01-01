package com.ellifo.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ellifo.backend.component.PdfComponent;
import com.ellifo.backend.entity.AcademicYear;
import com.ellifo.backend.entity.FeePayment;
import com.ellifo.backend.entity.FeeStructure;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.PaymentMode;
import com.ellifo.backend.entity.Student;
import com.ellifo.backend.entity.StudentFee;
import com.ellifo.backend.entity.StudentFeeStatus;
import com.ellifo.backend.repository.FeePaymentRepository;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.mail.javamail.JavaMailSender;

class FeeReceiptServiceTest {
  @TempDir Path tempDir;

  @Test
  void generatesAndPersistsReceiptWithConfiguredPublicApiUrl() throws Exception {
    PdfComponent pdfComponent = mock(PdfComponent.class);
    FeePaymentRepository payments = mock(FeePaymentRepository.class);
    JavaMailSender mailSender = mock(JavaMailSender.class);
    byte[] pdf = "%PDF-fixture".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
    when(pdfComponent.generate(anyString(), anyMap())).thenReturn(pdf);

    FeeReceiptService service = new FeeReceiptService(pdfComponent, new LiveResourceService(), payments, mailSender);
    ReflectionTestUtils.setField(service, "publicApiBaseUrl", "https://ellifo.com/api/");
    ReflectionTestUtils.setField(service, "receiptDirectory", tempDir.resolve("receipts").toString());

    Organization organization = new Organization();
    organization.setName("Receipt Fixture School");
    Student student = new Student();
    student.setFirstName("Fixture");
    student.setLastName("Student");
    student.setClassName("Grade 4");
    student.setSection("A");
    AcademicYear year = new AcademicYear();
    year.setName("2026-2027");
    FeeStructure structure = new FeeStructure();
    structure.setFeeName("Tuition fixture");
    StudentFee studentFee = new StudentFee();
    studentFee.setStudent(student);
    studentFee.setAcademicYear(year);
    studentFee.setFeeStructure(structure);
    studentFee.setTotalAmount(new BigDecimal("100.00"));
    studentFee.setPaidAmount(new BigDecimal("30.00"));
    studentFee.setBalanceAmount(new BigDecimal("70.00"));
    studentFee.setStatus(StudentFeeStatus.partial);
    FeePayment payment = new FeePayment();
    payment.setOrganization(organization);
    payment.setStudentFee(studentFee);
    payment.setAmount(new BigDecimal("30.00"));
    payment.setPaymentDate(LocalDate.of(2026, 12, 25));
    payment.setPaymentMode(PaymentMode.cash);
    payment.setReceiptNumber("RCP-FIXTURE-1");
    when(payments.save(payment)).thenReturn(payment);

    service.ensureReceipt(payment, false);

    assertThat(payment.getReceiptPdfUrl())
        .startsWith("https://ellifo.com/api/uploads/fee-receipts/")
        .endsWith(".pdf")
        .doesNotContain("localhost");
    String filename = payment.getReceiptPdfUrl().substring(payment.getReceiptPdfUrl().lastIndexOf('/') + 1);
    assertThat(Files.readAllBytes(tempDir.resolve("receipts").resolve(filename))).containsExactly(pdf);
    verify(payments).save(payment);
  }
}
