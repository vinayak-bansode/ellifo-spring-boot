package com.ellifo.backend.controller.uicontroller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import java.time.LocalDate;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Server rendered entry points for product modules that already have JSON APIs. */
@Controller
public class ProductModulePageController {
  private record ModulePage(String title, String subtitle, String endpoint, String active) {}

  private static final Map<String, ModulePage> PAGES = Map.ofEntries(
      Map.entry("/homework", new ModulePage("Homework", "Create assignments, track due dates, and review student work.", "/homework/class", "homework")),
      Map.entry("/study-materials", new ModulePage("Study materials", "Share class resources and learning files with students.", "/study-materials", "study-materials")),
      Map.entry("/syllabus", new ModulePage("Syllabus library", "Browse and manage course syllabi and class assignments.", "/syllabi/mappings", "syllabus")),
      Map.entry("/syllabus-library", new ModulePage("Syllabus library", "Browse and manage course syllabi and class assignments.", "/syllabi/mappings", "syllabus")),
      Map.entry("/my-syllabus", new ModulePage("My syllabus", "View the syllabus assigned to your classes.", "/syllabi/viewer/mappings", "syllabus")),
      Map.entry("/lesson-plans", new ModulePage("Lesson plans", "Plan teaching, track syllabus coverage, and review lesson resources.", "/lesson-plans", "lesson-plans")),
      Map.entry("/exams", new ModulePage("Assessments and exams", "Manage exam schedules, marks, and published results.", "/exams", "exams")),
      Map.entry("/events", new ModulePage("Events and announcements", "Manage school events and announcements for the academic calendar.", "/academic-planner", "events")),
      Map.entry("/academic-planner/list", new ModulePage("Events and announcements", "Manage school events and announcements for the academic calendar.", "/academic-planner", "events")),
      Map.entry("/holidays", new ModulePage("Holidays", "Review holidays and important dates in the school calendar.", "/academic-planner/holidays/list", "holidays")),
      Map.entry("/admissions", new ModulePage("Admissions", "Review enquiries, manage admission applications, and convert accepted applicants.", "/admissions", "admissions")),
      Map.entry("/enquiries", new ModulePage("Enquiries", "Track prospective families and manage enquiry follow-ups.", "/enquiries", "admissions")),
      Map.entry("/fees", new ModulePage("Fee management", "Review fee structures, assignments, and collection activity.", "/fee/summary", "fees")),
      Map.entry("/fee/fee-structures", new ModulePage("Fee structures", "Configure the fees available for each class and academic year.", "/fee/structure", "fees")),
      Map.entry("/fee/assign", new ModulePage("Assign fees", "Assign a fee structure to students and review their balances.", "/fee/pending", "fees")),
      Map.entry("/fee/collection", new ModulePage("Fee collection", "Record and review fee payments.", "/fee/pending", "fees")),
      Map.entry("/reports", new ModulePage("Reports", "Review generated school reports and download completed files.", "/reports/list", "reports")),
      Map.entry("/history", new ModulePage("Activity history", "Review recent school activity and administrative changes.", "/history", "history")),
      Map.entry("/team", new ModulePage("Team", "Manage staff accounts and school roles.", "/users", "team")),
      Map.entry("/access-control", new ModulePage("Access control", "Review roles and the permissions available across Ellifo.", "/users/permissions/structure", "access-control")),
      Map.entry("/profile", new ModulePage("My profile", "View and update your school account details.", "/users/me", "profile")),
      Map.entry("/settings", new ModulePage("Settings", "Manage school preferences and account settings.", "/configs", "settings")),
      Map.entry("/billing", new ModulePage("Billing", "Review subscription and billing information for your school.", "/billing", "billing")),
      Map.entry("/skills", new ModulePage("Skills", "Manage student skills and review assessment results.", "/skills", "skills")),
      Map.entry("/online-tests", new ModulePage("Online tests", "Create online tests and review student results.", "/online-tests", "online-tests")),
      Map.entry("/templates", new ModulePage("Documents", "Generate and manage school documents and reports.", "/pdf-generation/report-card/configs", "documents")),
      Map.entry("/templates/report-cards", new ModulePage("Report cards", "Generate and manage student report cards.", "/pdf-generation/report-card/configs", "documents")),
      Map.entry("/templates/certificates", new ModulePage("Certificates", "Generate school certificates for students.", "/pdf-generation/organization/documents", "documents")),
      Map.entry("/templates/id-cards", new ModulePage("ID cards", "Generate student and staff identity cards.", "/pdf-generation/organization/documents", "documents")),
      Map.entry("/templates/leaving-certificates", new ModulePage("Leaving certificates", "Generate student leaving certificates.", "/pdf-generation/organization/documents", "documents")),
      Map.entry("/templates/bonafide", new ModulePage("Bonafide certificates", "Generate student bonafide certificates.", "/pdf-generation/organization/documents", "documents")),
      Map.entry("/transport/live", new ModulePage("Live transport", "Monitor active school trips and their current progress.", "/transport/trips/active", "transport")),
      Map.entry("/transport/routes", new ModulePage("Transport routes", "Manage route stops, assigned vehicles, drivers, and students.", "/transport/routes", "transport")),
      Map.entry("/transport/routes/form", new ModulePage("Transport route", "Create or update a school transport route.", "/transport/routes", "transport")),
      Map.entry("/transport/routes/detail", new ModulePage("Route details", "Review route stops, vehicle, driver, and assigned students.", "/transport/routes", "transport")),
      Map.entry("/transport/vehicles", new ModulePage("Transport vehicles", "Manage buses and vans and their school assignments.", "/transport/vehicles", "transport")),
      Map.entry("/transport/trips", new ModulePage("Transport trips", "Review scheduled and completed school trips.", "/transport/trips", "transport")),
      Map.entry("/transport/trips/detail", new ModulePage("Trip details", "Review a trip and its stop progress.", "/transport/trips", "transport")),
      Map.entry("/transport/students", new ModulePage("Student transport", "Manage route and stop assignments for students.", "/transport/assignments", "transport")),
      Map.entry("/transport/my-bus", new ModulePage("My bus", "View your assigned school transport route.", "/transport/my-transport", "transport")),
      Map.entry("/organization/academic-year", new ModulePage("Academic years", "Manage school years and their student transitions.", "/academic-years", "academic-years")),
      Map.entry("/organization/migration", new ModulePage("Academic migration", "Review migration history and move students between academic years.", "/migration/history", "migration")),
      Map.entry("/organization/organization-page", new ModulePage("Organization", "View your school profile and organization details.", "/organizations", "organization")),
      Map.entry("/organization/configs", new ModulePage("Organization settings", "Configure school integrations and organization preferences.", "/configs", "settings")));

  @GetMapping(value = {
      "/homework", "/study-materials", "/syllabus", "/syllabus-library", "/my-syllabus",
      "/lesson-plans", "/exams", "/events", "/academic-planner/list", "/holidays",
      "/admissions", "/enquiries", "/fees", "/fee/fee-structures", "/fee/assign", "/fee/collection",
      "/reports", "/history", "/team", "/access-control", "/profile", "/settings", "/billing",
      "/skills", "/online-tests",
      "/templates", "/templates/report-cards", "/templates/certificates",
      "/templates/id-cards", "/templates/leaving-certificates", "/templates/bonafide",
      "/transport/live", "/transport/routes", "/transport/routes/form",
      "/transport/routes/detail", "/transport/vehicles", "/transport/trips", "/transport/trips/detail",
      "/transport/students", "/transport/my-bus", "/organization/academic-year", "/organization/migration",
      "/organization/organization-page", "/organization/configs"
  }, produces = MediaType.TEXT_HTML_VALUE)
  public String modulePage(HttpServletRequest request, Model model) {
    ModulePage page = PAGES.get(request.getRequestURI());
    if (page == null) return "error";
    String endpoint = page.endpoint();
    if ("/holidays".equals(request.getRequestURI())) {
      LocalDate today = LocalDate.now();
      endpoint += "?year=" + today.getYear() + "&month=" + today.getMonthValue();
    }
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
    model.addAttribute("activeNav", page.active());
    model.addAttribute("currentPath", request.getRequestURI());
    model.addAttribute("moduleNav", navigationFor(page.active()));
    return "product/module-workspace";
  }

  private List<Map<String, String>> navigationFor(String active) {
    return switch (active) {
      case "fees" -> List.of(link("Fee structures", "/fee/fee-structures"), link("Assign fees", "/fee/assign"), link("Fee collection", "/fee/collection"));
      case "admissions" -> List.of(link("Enquiries", "/enquiries"), link("Admissions", "/admissions"));
      case "syllabus" -> List.of(link("Syllabus library", "/syllabus-library"), link("My syllabus", "/my-syllabus"));
      case "events" -> List.of(link("Events", "/events"), link("Holidays", "/holidays"));
      case "organization", "settings" -> List.of(link("Organization", "/organization/organization-page"), link("Settings", "/organization/configs"), link("Academic years", "/organization/academic-year"), link("Migration", "/organization/migration"));
      case "transport" -> List.of(link("Routes", "/transport/routes"), link("Vehicles", "/transport/vehicles"), link("Trips", "/transport/trips"), link("Student transport", "/transport/students"), link("Live tracking", "/transport/live"));
      case "timetable" -> List.of(link("Class timetable", "/timetable/class"), link("Lecture timetable", "/lecture-timetable"));
      case "attendance" -> List.of(link("Class attendance", "/attendance/class"), link("Subject attendance", "/attendance/subject"), link("Reports", "/attendance/reports"));
      case "documents" -> List.of(link("Report cards", "/templates/report-cards"), link("Certificates", "/templates/certificates"), link("ID cards", "/templates/id-cards"), link("Leaving certificates", "/templates/leaving-certificates"), link("Bonafide", "/templates/bonafide"));
      case "online-tests" -> List.of(link("Online tests", "/online-tests"));
      default -> List.of();
    };
  }

  private Map<String, String> link(String title, String href) {
    return Map.of("title", title, "href", href);
  }
}
