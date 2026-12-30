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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Controller handling admission and enquiry UI routes and public enrollment form URLs.
 * Self-contained page model preparation.
 */
@Controller
@RequiredArgsConstructor
public class AdmissionWebController {

  @GetMapping(value = "/admissions", produces = MediaType.TEXT_HTML_VALUE)
  public String admissions(HttpServletRequest request, Model model) {
    populateAdmissionModel("Admissions", "Review enquiries, manage admission applications, and convert accepted applicants.", "/admissions", "admissions", request, model);
    return "product/admissions/admissions";
  }

  @GetMapping(value = "/enquiries", produces = MediaType.TEXT_HTML_VALUE)
  public String enquiries(HttpServletRequest request, Model model) {
    populateAdmissionModel("Enquiries", "Track prospective families and manage enquiry follow-ups.", "/enquiries", "enquiries", request, model);
    return "product/enquiries/enquiries";
  }

  @GetMapping(value = "/enquiries/form", produces = MediaType.TEXT_HTML_VALUE)
  public String enquiryForm(@RequestParam(required = false) Integer id, Model model) {
    model.addAttribute("pageTitle", id == null ? "Add enquiry" : "Edit enquiry");
    model.addAttribute("pageSubtitle", "Capture a prospective family and record their enquiry details.");
    model.addAttribute("activeNav", "enquiries");
    model.addAttribute("enquiryId", id);
    return "product/enquiries/enquiry-form";
  }

  @GetMapping(value = "/admissions/form", produces = MediaType.TEXT_HTML_VALUE)
  public String admissionForm(@RequestParam(required = false) Integer id, Model model) {
    model.addAttribute("pageTitle", id == null ? "Add admission" : "Edit admission");
    model.addAttribute("pageSubtitle", "Enter applicant details and review the application information.");
    model.addAttribute("activeNav", "admissions");
    model.addAttribute("admissionId", id);
    return "product/admissions/admission-form";
  }

  @GetMapping(value = "/admissions/form-configuration", produces = MediaType.TEXT_HTML_VALUE)
  public String admissionFormConfiguration(Model model) {
    model.addAttribute("pageTitle", "Admission form configuration");
    model.addAttribute("pageSubtitle", "Choose which fields appear and which fields are required.");
    model.addAttribute("activeNav", "admissions");
    model.addAttribute("configurationType", "admissions");
    return "product/enrollment/form-configuration";
  }

  @GetMapping(value = "/enquiries/form-configuration", produces = MediaType.TEXT_HTML_VALUE)
  public String enquiryFormConfiguration(Model model) {
    model.addAttribute("pageTitle", "Enquiry form configuration");
    model.addAttribute("pageSubtitle", "Choose which fields appear and which fields are required.");
    model.addAttribute("activeNav", "enquiries");
    model.addAttribute("configurationType", "enquiries");
    return "product/enrollment/form-configuration";
  }

  @GetMapping(value = "/public/enquiry/{publicToken}/form", produces = MediaType.TEXT_HTML_VALUE)
  public String publicEnquiry(@PathVariable String publicToken, Model model) {
    model.addAttribute("publicToken", publicToken);
    model.addAttribute("formType", "enquiry");
    return "public/form";
  }

  @GetMapping(value = "/public/admission/{publicToken}/form", produces = MediaType.TEXT_HTML_VALUE)
  public String publicAdmission(@PathVariable String publicToken, Model model) {
    model.addAttribute("publicToken", publicToken);
    model.addAttribute("formType", "admission");
    return "public/form";
  }

  private void populateAdmissionModel(String title, String subtitle, String endpoint, String activeNav, HttpServletRequest request, Model model) {
    model.addAttribute("pageTitle", title);
    model.addAttribute("pageSubtitle", subtitle);
    model.addAttribute("moduleApiPath", endpoint);
    model.addAttribute("modulePageMode", "list");
    model.addAttribute("moduleRecordId", request.getParameter("id"));
    model.addAttribute("moduleUnavailableReason", "");
    model.addAttribute("activeNav", activeNav);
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
