package com.ellifo.backend.controller.uicontroller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Controller handling Document Templates and Certificate/Report Card Generation UI page entry points.
 * Self-contained page model preparation.
 */
@Controller
@RequiredArgsConstructor
public class DocumentWebController {

  @GetMapping(value = "/templates", produces = MediaType.TEXT_HTML_VALUE)
  public String templates(HttpServletRequest request, Model model) {
    populateDocumentModel("Documents", "Manage reusable school document templates.", "/templates", request, model);
    return "product/documents/document-generation";
  }

  @GetMapping(value = "/templates/report-cards", produces = MediaType.TEXT_HTML_VALUE)
  public String reportCards(HttpServletRequest request, Model model) {
    populateDocumentModel("Report cards", "Generate and manage student report cards.", "/pdf-generation/report-card/configs", request, model);
    return "product/documents/document-generation";
  }

  @GetMapping(value = "/templates/certificates", produces = MediaType.TEXT_HTML_VALUE)
  public String certificates(HttpServletRequest request, Model model) {
    populateDocumentModel("Certificates", "Generate school certificates for students.", "/pdf-generation/organization/documents", request, model);
    return "product/documents/document-generation";
  }

  @GetMapping(value = "/templates/id-cards", produces = MediaType.TEXT_HTML_VALUE)
  public String idCards(HttpServletRequest request, Model model) {
    populateDocumentModel("ID cards", "Generate student and staff identity cards.", "/pdf-generation/organization/documents", request, model);
    return "product/documents/document-generation";
  }

  @GetMapping(value = "/templates/leaving-certificates", produces = MediaType.TEXT_HTML_VALUE)
  public String leavingCertificates(HttpServletRequest request, Model model) {
    populateDocumentModel("Leaving certificates", "Generate student leaving certificates.", "/pdf-generation/organization/documents", request, model);
    return "product/documents/document-generation";
  }

  @GetMapping(value = "/templates/bonafide", produces = MediaType.TEXT_HTML_VALUE)
  public String bonafideCertificates(HttpServletRequest request, Model model) {
    populateDocumentModel("Bonafide certificates", "Generate student bonafide certificates.", "/pdf-generation/organization/documents", request, model);
    return "product/documents/document-generation";
  }

  @GetMapping(value = "/templates/generated", produces = MediaType.TEXT_HTML_VALUE)
  public String generatedDocuments(HttpServletRequest request, Model model) {
    populateDocumentModel("Generated documents", "Find, download, and manage documents created for your school.", "/pdf-generation/organization/documents", request, model);
    return "product/documents/document-generation";
  }

  @GetMapping(value = "/templates/report-cards/reportcards", produces = MediaType.TEXT_HTML_VALUE)
  public String bulkReportCards(HttpServletRequest request, Model model) {
    populateDocumentModel("Bulk report cards", "Generate and download report cards for a class.", "/pdf-generation/report-card/configs", request, model);
    return "product/documents/document-generation";
  }

  @GetMapping(value = "/templates/report-cards/lms-generation", produces = MediaType.TEXT_HTML_VALUE)
  public String lmsReportCardGeneration(HttpServletRequest request, Model model) {
    populateDocumentModel("Report card generation", "Configure and generate student report cards.", "/pdf-generation/report-card/configs", request, model);
    return "product/documents/document-generation";
  }

  @GetMapping(value = "/templates/id-cards/generate", produces = MediaType.TEXT_HTML_VALUE)
  public String generateIdCards(HttpServletRequest request, Model model) {
    populateDocumentModel("Generate ID cards", "Create student ID cards for a class or student.", "/pdf-generation/organization/documents", request, model);
    return "product/documents/document-generation";
  }

  @GetMapping(value = "/templates/leaving-certificates/generate", produces = MediaType.TEXT_HTML_VALUE)
  public String generateLeavingCertificate(HttpServletRequest request, Model model) {
    populateDocumentModel("Generate leaving certificate", "Prepare a leaving certificate for a student.", "/pdf-generation/organization/documents", request, model);
    return "product/documents/document-generation";
  }

  @GetMapping(value = "/templates/bonafide/generate", produces = MediaType.TEXT_HTML_VALUE)
  public String generateBonafideCertificate(HttpServletRequest request, Model model) {
    populateDocumentModel("Generate bonafide certificate", "Prepare a bonafide certificate for a student.", "/pdf-generation/organization/documents", request, model);
    return "product/documents/document-generation";
  }

  @GetMapping(value = "/templates/certificates/generate", produces = MediaType.TEXT_HTML_VALUE)
  public String generateCertificate(HttpServletRequest request, Model model) {
    populateDocumentModel("Generate certificate", "Prepare a certificate for a student.", "/pdf-generation/organization/documents", request, model);
    return "product/documents/document-generation";
  }

  private void populateDocumentModel(String title, String subtitle, String endpoint, HttpServletRequest request, Model model) {
    model.addAttribute("pageTitle", title);
    model.addAttribute("pageSubtitle", subtitle);
    model.addAttribute("moduleApiPath", endpoint);
    model.addAttribute("modulePageMode", "list");
    model.addAttribute("moduleRecordId", request.getParameter("id"));
    model.addAttribute("moduleUnavailableReason", "");
    model.addAttribute("activeNav", request.getRequestURI().startsWith("/templates/report-cards")
        ? "report-cards" : "documents");
    model.addAttribute("currentPath", request.getRequestURI());
    model.addAttribute("isStudent", isStudent());
    model.addAttribute("moduleNav", List.of());
  }

  private boolean isStudent() {
    var authentication = SecurityContextHolder.getContext().getAuthentication();
    return authentication instanceof JwtAuthenticationToken jwt
        && "STUDENT".equalsIgnoreCase(jwt.getToken().getClaimAsString("role"));
  }
}
