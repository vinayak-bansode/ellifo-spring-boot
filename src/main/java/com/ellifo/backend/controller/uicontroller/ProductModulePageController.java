package com.ellifo.backend.controller.uicontroller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.ui.Model;

/**
 * Server rendered entry points for product modules that already have JSON APIs.
 */
@Component
public class ProductModulePageController {
  private record ModulePage(String title, String subtitle, String endpoint, String active) {
  }

  private static final Map<String, ModulePage> PAGES = Map.ofEntries(
      Map.entry("/homework",
          new ModulePage("Homework", "Create assignments, track due dates, and review student work.", "/homework/class",
              "homework")),
      Map.entry("/study-materials",
          new ModulePage("Study materials", "Share class resources and learning files with students.",
              "/study-materials/list", "study-materials")),
      Map.entry("/syllabus",
          new ModulePage("Syllabus library", "Browse and manage course syllabi and class assignments.",
              "/syllabi/mappings", "syllabus")),
      Map.entry("/syllabus-library",
          new ModulePage("Syllabus library", "Browse and manage course syllabi and class assignments.",
              "/syllabi/mappings", "syllabus")),
      Map.entry("/syllabus-library/assignments",
          new ModulePage("Syllabus assignments", "Assign a syllabus to classes and track course coverage.",
              "/syllabi/mappings", "syllabus")),
      Map.entry("/my-syllabus",
          new ModulePage("My syllabus", "View the syllabus assigned to your classes.", "/syllabi/viewer/mappings",
              "syllabus")),
      Map.entry("/lesson-plans",
          new ModulePage("Lesson plans", "Plan teaching, track syllabus coverage, and review lesson resources.",
              "/lesson-plans/list", "lesson-plans")),
      Map.entry("/exams",
          new ModulePage("Assessments and exams", "Manage exam schedules, marks, and published results.", "/exams/list",
              "exams")),
      Map.entry("/events",
          new ModulePage("Events and announcements",
              "Manage school events and announcements for the academic calendar.", "/academic-planner/list?type=All&page=1&limit=500", "events")),
      Map.entry("/academic-planner/list",
          new ModulePage("Events and announcements",
              "Manage school events and announcements for the academic calendar.", "/academic-planner/list?type=All&page=1&limit=500", "events")),
      Map.entry("/academic-planner",
          new ModulePage("Events and announcements",
              "Manage school events and announcements for the academic calendar.", "/academic-planner/list?type=All&page=1&limit=500", "events")),
      Map.entry("/academic-planner/form",
          new ModulePage("Events and announcements",
              "Manage school events and announcements for the academic calendar.", "/academic-planner/list?type=All&page=1&limit=500", "events")),
      Map.entry("/academic-planner/detail",
          new ModulePage("Events and announcements",
              "Manage school events and announcements for the academic calendar.", "/academic-planner", "events")),
      Map.entry("/holidays",
          new ModulePage("Holidays", "Review holidays and important dates in the school calendar.",
              "/academic-planner/list?type=Holiday&status=Published&page=1&limit=500", "holidays")),
      Map.entry("/admissions",
          new ModulePage("Admissions",
              "Review enquiries, manage admission applications, and convert accepted applicants.", "/admissions",
              "admissions")),
      Map.entry("/enquiries",
          new ModulePage("Enquiries", "Track prospective families and manage enquiry follow-ups.", "/enquiries",
              "enquiries")),
      Map.entry("/fees",
          new ModulePage("Fee management", "Review fee structures, assignments, and collection activity.",
              "/fee/summary", "fees")),
      Map.entry("/fee",
          new ModulePage("Fee management", "Review fee structures, assignments, and collection activity.",
              "/fee/summary", "fees")),
      Map.entry("/fee/fee-structures",
          new ModulePage("Fee structures", "Configure the fees available for each class and academic year.",
              "/fee/structure", "fee-structures")),
      Map.entry("/fee/assign",
          new ModulePage("Assign fees", "Assign a fee structure to students and review their balances.", "/fee/pending",
              "fee-assign")),
      Map.entry("/fee/collection",
          new ModulePage("Fee collection", "Record and review fee payments.", "/fee/pending", "fee-collection")),
      Map.entry("/reports",
          new ModulePage("Reports", "Review generated school reports and download completed files.", "/reports/list",
              "reports")),
      Map.entry("/history",
          new ModulePage("Activity history", "Review recent school activity and administrative changes.", "",
              "history")),
      Map.entry("/team", new ModulePage("Team", "Manage staff accounts and school roles.", "/users", "team")),
      Map.entry("/access-control",
          new ModulePage("Access control", "Review roles and the permissions available across Ellifo.",
              "/users/permissions/structure", "access-control")),
      Map.entry("/profile",
          new ModulePage("My profile", "View and update your school account details.", "/users/me", "profile")),
      Map.entry("/settings",
          new ModulePage("Settings", "Manage school preferences and account settings.", "/configs", "settings")),
      Map.entry("/billing",
          new ModulePage("Billing", "Review subscription and billing information for your school.", "", "billing")),
      Map.entry("/skills",
          new ModulePage("Skills", "Manage student skills and review assessment results.", "/skills/list", "skills")),
      Map.entry("/online-tests",
          new ModulePage("Online tests", "Create online tests and review student results.", "/online-tests/list",
              "online-tests")),
      Map.entry("/templates",
          new ModulePage("Documents", "Manage reusable school document templates.", "/templates", "documents")),
      Map.entry("/templates/report-cards",
          new ModulePage("Report cards", "Generate and manage student report cards.",
              "/pdf-generation/report-card/configs", "documents")),
      Map.entry("/templates/certificates",
          new ModulePage("Certificates", "Generate school certificates for students.",
              "/pdf-generation/organization/documents", "documents")),
      Map.entry("/templates/id-cards",
          new ModulePage("ID cards", "Generate student and staff identity cards.",
              "/pdf-generation/organization/documents", "documents")),
      Map.entry("/templates/leaving-certificates",
          new ModulePage("Leaving certificates", "Generate student leaving certificates.",
              "/pdf-generation/organization/documents", "documents")),
      Map.entry("/templates/bonafide",
          new ModulePage("Bonafide certificates", "Generate student bonafide certificates.",
              "/pdf-generation/organization/documents", "documents")),
      Map.entry("/templates/generated",
          new ModulePage("Generated documents", "Find, download, and manage documents created for your school.",
              "/pdf-generation/organization/documents", "documents")),
      Map.entry("/templates/report-cards/reportcards",
          new ModulePage("Bulk report cards", "Generate and download report cards for a class.",
              "/pdf-generation/report-card/configs", "documents")),
      Map.entry("/templates/report-cards/lms-generation",
          new ModulePage("Report card generation", "Configure and generate student report cards.",
              "/pdf-generation/report-card/configs", "documents")),
      Map.entry("/templates/id-cards/generate",
          new ModulePage("Generate ID cards", "Create student ID cards for a class or student.",
              "/pdf-generation/organization/documents", "documents")),
      Map.entry("/templates/leaving-certificates/generate",
          new ModulePage("Generate leaving certificate", "Prepare a leaving certificate for a student.",
              "/pdf-generation/organization/documents", "documents")),
      Map.entry("/templates/bonafide/generate",
          new ModulePage("Generate bonafide certificate", "Prepare a bonafide certificate for a student.",
              "/pdf-generation/organization/documents", "documents")),
      Map.entry("/templates/certificates/generate",
          new ModulePage("Generate certificate", "Prepare a certificate for a student.",
              "/pdf-generation/organization/documents", "documents")),
      Map.entry("/transport/live",
          new ModulePage("Live transport", "Monitor active school trips and their current progress.",
              "/transport/trips/active", "transport")),
      Map.entry("/transport/routes",
          new ModulePage("Transport routes", "Manage route stops, assigned vehicles, drivers, and students.",
              "/transport/routes", "transport")),
      Map.entry("/transport/routes/form",
          new ModulePage("Transport route", "Create or update a school transport route.", "/transport/routes",
              "transport")),
      Map.entry("/transport/routes/detail",
          new ModulePage("Route details", "Review route stops, vehicle, driver, and assigned students.",
              "/transport/routes", "transport")),
      Map.entry("/transport/vehicles",
          new ModulePage("Transport vehicles", "Manage buses and vans and their school assignments.",
              "/transport/vehicles", "transport")),
      Map.entry("/transport/trips",
          new ModulePage("Transport trips", "Review scheduled and completed school trips.", "/transport/trips",
              "transport")),
      Map.entry("/transport/trips/detail",
          new ModulePage("Trip details", "Review a trip and its stop progress.", "/transport/trips", "transport")),
      Map.entry("/transport/students",
          new ModulePage("Student transport", "Manage route and stop assignments for students.",
              "/transport/assignments", "transport")),
      Map.entry("/transport/my-bus",
          new ModulePage("My bus", "View your assigned school transport route.", "/transport/my-transport",
              "transport")),
      Map.entry("/organization/academic-year",
          new ModulePage("Academic years", "Manage school years and their student transitions.", "/academic-years",
              "academic-years")),
      Map.entry("/organization/migration",
          new ModulePage("Academic migration", "Review migration history and move students between academic years.",
              "/migration/history", "migration")),
      Map.entry("/organization/organization-page",
          new ModulePage("Organization", "View your school profile and organization details.", "/organizations",
              "organization")),
      Map.entry("/organization",
          new ModulePage("Organization", "View and manage your school profile and organization details.",
              "/organizations", "organization")),
      Map.entry("/organization/configs", new ModulePage("Organization settings",
          "Configure school integrations and organization preferences.", "/configs", "settings")));

  public String modulePage(HttpServletRequest request, Model model) {
    var authentication = SecurityContextHolder.getContext().getAuthentication();
    String role = authentication instanceof JwtAuthenticationToken jwt
        ? jwt.getToken().getClaimAsString("role") : "ADMIN";
    boolean student = "STUDENT".equalsIgnoreCase(role);
    String path = request.getRequestURI();
    if (student && ("/syllabus".equals(path) || "/syllabus-library".equals(path)
        || "/syllabus-library/assignments".equals(path))) return "redirect:/my-syllabus";
    if ("/syllabus".equals(path)) return "redirect:/syllabus-library";
    if ("/my-syllabus".equals(path) && !student) return "redirect:/syllabus-library";
    ModulePage page = PAGES.get(request.getRequestURI());
    if (page == null)
      return "error";
    String endpoint = page.endpoint();
    if (request.getRequestURI().startsWith("/transport/routes/")
        || request.getRequestURI().equals("/transport/trips/detail")) {
      String id = request.getParameter("id");
      if (id != null && id.matches("\\d+")) {
        endpoint += "/" + id;
      }
    }
    model.addAttribute("pageTitle", page.title());
    model.addAttribute("pageSubtitle", page.subtitle());
    model.addAttribute("moduleApiPath", endpoint);
    model.addAttribute("modulePageMode", request.getRequestURI().startsWith("/academic-planner/")
        ? request.getRequestURI().substring("/academic-planner/".length()) : "list");
    model.addAttribute("moduleRecordId", request.getParameter("id"));
    model.addAttribute("moduleUnavailableReason", unavailableReason(request.getRequestURI()));
    model.addAttribute("activeNav", page.active());
    String pageAssetKey = "/fee".equals(request.getRequestURI()) ? "fees"
        : request.getRequestURI().substring(1).replace('/', '-');
    model.addAttribute("currentPath", request.getRequestURI());
    model.addAttribute("isStudent", student);
    List<Map<String, String>> moduleNav = new java.util.ArrayList<>(navigationFor(page.active()));
    if (student) moduleNav.removeIf(item -> !"/my-syllabus".equals(item.get("href")));
    else moduleNav.removeIf(item -> "/my-syllabus".equals(item.get("href")));
    model.addAttribute("moduleNav", moduleNav);
    if ("documents".equals(page.active())) return "product/documents/document-generation";
    return "product/" + pageAssetKey + "/" + pageAssetKey;
  }

  private String unavailableReason(String path) {
    if ("/history".equals(path))
      return "Activity history is unavailable because the existing REST API does not expose a general activity-history endpoint.";
    if ("/billing".equals(path))
      return "Billing is unavailable because no billing or payment provider API is configured.";
    return "";
  }

  private List<Map<String, String>> navigationFor(String active) {
    return switch (active) {
      case "fees", "fee-structures", "fee-assign", "fee-collection" -> List.of(
          link("Fee dashboard", "/fees"), link("Fee structures", "/fee/fee-structures"),
          link("Assign fees", "/fee/assign"), link("Fee collection", "/fee/collection"));
      case "admissions", "enquiries" -> List.of(link("Enquiries", "/enquiries"), link("Admissions", "/admissions"));
      case "syllabus" -> List.of(link("Syllabus library", "/syllabus-library"), link("Class assignment", "/syllabus-library/assignments"), link("My syllabus", "/my-syllabus"));
      case "events" -> List.of();
      case "organization", "settings" ->
        List.of(link("Organization", "/organization/organization-page"), link("Settings", "/organization/configs"),
            link("Academic years", "/organization/academic-year"), link("Migration", "/organization/migration"));
      case "transport" -> List.of(link("Routes", "/transport/routes"), link("Vehicles", "/transport/vehicles"),
          link("Trips", "/transport/trips"), link("Student transport", "/transport/students"),
          link("Live tracking", "/transport/live"));
      case "timetable" ->
        List.of(link("Class timetable", "/timetable/class"), link("Lecture timetable", "/lecture-timetable"));
      case "attendance" -> List.of(link("Class attendance", "/attendance/class"),
          link("Subject attendance", "/attendance/subject"), link("Reports", "/attendance/reports"));
      case "documents" -> List.of(link("Report cards", "/templates/report-cards"),
          link("Certificates", "/templates/certificates"), link("ID cards", "/templates/id-cards"),
          link("Leaving certificates", "/templates/leaving-certificates"), link("Bonafide", "/templates/bonafide"),
          link("Generated documents", "/templates/generated"));
      case "exams", "online-tests", "skills" -> List.of(link("Exams", "/exams"),
          link("Online tests", "/online-tests"), link("Skills", "/skills"));
      default -> List.of();
    };
  }

  private Map<String, String> link(String title, String href) {
    return Map.of("title", title, "href", href);
  }
}
