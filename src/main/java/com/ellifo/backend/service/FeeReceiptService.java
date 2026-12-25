package com.ellifo.backend.service;

import com.ellifo.backend.component.PdfComponent;
import com.github.jknack.handlebars.Handlebars;
import com.ellifo.backend.entity.FeePayment;
import com.ellifo.backend.entity.Student;
import com.ellifo.backend.repository.FeePaymentRepository;
import jakarta.mail.internet.MimeMessage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@RequiredArgsConstructor
public class FeeReceiptService {
  private static final Logger log = LoggerFactory.getLogger(FeeReceiptService.class);
  private final PdfComponent pdfComponent;
  private final FeePaymentRepository payments;
  private final JavaMailSender mailSender;
  @Value("${spring.mail.username:}")
  private String senderAddress;
  @Value("${app.public-api-base-url:http://localhost:3000/api}")
  private String publicApiBaseUrl;
  @Value("${app.storage.fee-receipts-dir:uploads/fee-receipts}")
  private String receiptDirectory;

  public void ensureReceipt(FeePayment payment, boolean emailAfterCommit) {
    if (payment.getReceiptPdfUrl() != null && !payment.getReceiptPdfUrl().isBlank()) return;
    Student student = payment.getStudentFee().getStudent();
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("school", payment.getOrganization().getName());
    values.put("number", payment.getReceiptNumber());
    values.put("date", payment.getPaymentDate());
    values.put("student", student.getFirstName() + " " + student.getLastName());
    values.put("fee", payment.getStudentFee().getFeeStructure().getFeeName());
    values.put("amount", payment.getAmount().toPlainString());
    values.put("mode", payment.getPaymentMode().name());
    values.put("balance", payment.getStudentFee().getBalanceAmount().toPlainString());
    byte[] pdf = pdfComponent.generate(renderReceipt(payment, values), Map.of());
    String filename = UUID.randomUUID() + ".pdf";
    try {
      Path directory = Path.of(receiptDirectory).toAbsolutePath().normalize();
      Files.createDirectories(directory);
      Files.write(directory.resolve(filename), pdf);
    } catch (IOException ex) {
      throw new IllegalStateException("Unable to store fee receipt", ex);
    }
    String baseUrl = publicApiBaseUrl == null ? "" : publicApiBaseUrl.trim().replaceAll("/+$", "");
    payment.setReceiptPdfUrl(baseUrl + "/uploads/fee-receipts/" + filename);
    payments.save(payment);
    if (emailAfterCommit) {
      if (TransactionSynchronizationManager.isSynchronizationActive()) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
          @Override public void afterCommit() { sendReceipt(payment, pdf); }
        });
      } else {
        sendReceipt(payment, pdf);
      }
    }
  }

  private String renderReceipt(FeePayment payment, Map<String, Object> values) {
    try {
      Student student = payment.getStudentFee().getStudent();
      var organization = payment.getOrganization();
      Map<String, Object> context = new LinkedHashMap<>();
      context.put("organizationName", values.get("school"));
      context.put("organizationLogo", organization.getLogoUrl());
      context.put("stampUrl", organization.getStampUrl());
      context.put("organizationAddress", java.util.stream.Stream.of(
          organization.getAddress(), organization.getCity(), organization.getState())
          .filter(value -> value != null && !value.isBlank()).collect(java.util.stream.Collectors.joining(", ")));
      context.put("organizationPhone", organization.getPhone());
      context.put("organizationEmail", organization.getEmail());
      context.put("receiptNumber", payment.getReceiptNumber());
      context.put("paymentDate", payment.getPaymentDate().toString());
      context.put("academicYear", payment.getStudentFee().getAcademicYear().getName());
      context.put("studentName", values.get("student"));
      context.put("studentClass", java.util.stream.Stream.of(student.getClassName(), student.getSection())
          .filter(value -> value != null && !value.isBlank()).collect(java.util.stream.Collectors.joining(" – ")));
      context.put("rollNumber", student.getRollNumber());
      context.put("admissionNumber", student.getAdmissionNumber());
      context.put("feeName", values.get("fee"));
      context.put("totalFee", payment.getStudentFee().getTotalAmount().toPlainString());
      context.put("amountPaid", values.get("amount"));
      context.put("previouslyPaid", payment.getStudentFee().getPaidAmount().subtract(payment.getAmount()).toPlainString());
      context.put("totalCollected", payment.getStudentFee().getPaidAmount().toPlainString());
      context.put("balanceAmount", values.get("balance"));
      context.put("feeStatus", payment.getStudentFee().getStatus().name());
      context.put("paymentModeKey", payment.getPaymentMode().name());
      context.put("paymentModeLabel", payment.getPaymentMode().name().replace('_', ' '));
      context.put("transactionRef", payment.getTransactionReference());
      context.put("notes", payment.getNotes());
      context.put("signatures", Map.of());
      String source = new String(new ClassPathResource("templates/fee/fee_receipt.html")
          .getInputStream().readAllBytes(), StandardCharsets.UTF_8);
      Handlebars handlebars = new Handlebars();
      handlebars.registerHelper("eq", (value, options) ->
          java.util.Objects.equals(
              java.util.Objects.toString(value, null),
              java.util.Objects.toString(options.param(0), null))
              ? options.fn() : options.inverse());
      handlebars.registerHelper("gt", (value, options) ->
          Double.parseDouble(java.util.Objects.toString(value))
              > Double.parseDouble(java.util.Objects.toString(options.param(0)))
              ? options.fn() : options.inverse());
      return handlebars.compileInline(source).apply(context);
    } catch (Exception ex) {
      throw new IllegalStateException("Unable to render fee receipt", ex);
    }
  }

  private void sendReceipt(FeePayment payment, byte[] pdf) {
    Student student = payment.getStudentFee().getStudent();
    Set<String> recipients = new LinkedHashSet<>();
    for (String email : new String[] {student.getEmail(), student.getParentEmail(),
        student.getFatherEmail(), student.getMotherEmail()}) {
      if (email != null && !email.isBlank()) recipients.add(email.trim());
    }
    for (String recipient : recipients) {
      try {
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true);
        if (senderAddress == null || senderAddress.isBlank()) {
          log.warn("Fee receipt email skipped because a sender address is not configured");
          return;
        }
        helper.setFrom(senderAddress);
        helper.setTo(recipient);
        helper.setSubject("Fee receipt " + payment.getReceiptNumber());
        helper.setText("Your fee payment receipt is attached.");
        helper.addAttachment(payment.getReceiptNumber() + ".pdf",
            new org.springframework.core.io.ByteArrayResource(pdf));
        mailSender.send(message);
      } catch (Exception ex) {
        log.warn("Could not email fee receipt for payment {}", payment.getId(), ex);
      }
    }
  }
}
