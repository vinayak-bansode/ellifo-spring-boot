package com.ellifo.backend.controller.uicontroller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Map;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import com.ellifo.backend.controller.PublicPageController;
import com.ellifo.backend.controller.StandardController;
import com.ellifo.backend.controller.StudentController;
import com.ellifo.backend.controller.SubjectController;
import com.ellifo.backend.controller.TeacherController;
import com.ellifo.backend.controller.TeacherLeaveController;
import com.ellifo.backend.security.RequiresPermission;

/**
 * MVC entry points for the server-rendered product shell. JSON API controllers
 * remain separate.
 */
@Controller
@RequiredArgsConstructor
public class ProductController {
  private final JwtDecoder jwtDecoder;
  private final SecurityContextRepository productSecurityContextRepository;
  private final WebsiteUiController websiteUiController;
  private final ProductModulePageController modulePageController;
  private final ProductErrorController productErrorController;
  private final StandardController standardController;
  private final StudentController studentController;
  private final TeacherController teacherController;
  private final SubjectController subjectController;
  private final TeacherLeaveController teacherLeaveController;
  private final PublicPageController publicPageController;

  @GetMapping("/")
  public String websiteHome(HttpServletRequest request, Authentication authentication, Model model) {
    return websiteUiController.home(request, authentication, model);
  }

  @GetMapping({
      "/{publicPage:[a-zA-Z0-9._-]+}",
      "/assets/{*publicAssetPath}",
      "/blog/{*publicBlogPath}",
      "/favicon/{*publicFaviconPath}"
  })
  public String publicWebsitePath(HttpServletRequest request) {
    return websiteUiController.publicWebsiteRedirect(request);
  }

  @GetMapping({"/product", "/product/"})
  public String productHome(Authentication authentication) {
    return authentication == null || authentication instanceof AnonymousAuthenticationToken
        ? "redirect:/login" : "redirect:/dashboard";
  }

  @GetMapping({ "/login", "/product/login" })
  public String loginPage(Authentication authentication, HttpServletRequest request, Model model) {
    return websiteUiController.login(request, authentication, model);
  }

  @GetMapping({ "/register", "/product/register" })
  public String registerPage(Authentication authentication, HttpServletRequest request, Model model) {
    return websiteUiController.register(request, authentication, model);
  }

  @GetMapping("/product/dashboard")
  public String dashboard(Authentication authentication, Model model) {
    return "redirect:/dashboard";
  }

  @GetMapping(value = "/dashboard", produces = MediaType.TEXT_HTML_VALUE)
  public String dashboardPage(Authentication authentication) {
    if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
      return "redirect:/login";
    }
    return "product/dashboard/dashboard";
  }

  @GetMapping(value = "/classes", produces = MediaType.TEXT_HTML_VALUE)
  public String classes(Authentication authentication, Model model) {
    return standardController.classes(authentication, model);
  }

  @GetMapping(value = "/students", produces = MediaType.TEXT_HTML_VALUE)
  @RequiresPermission(value = "VIEW_STUDENT", allowScoped = true)
  public String students(Authentication authentication, Model model) {
    return studentController.studentsPage(authentication, model);
  }

  @GetMapping(value = {"/students/new", "/students/form"}, produces = MediaType.TEXT_HTML_VALUE)
  @RequiresPermission(value = "VIEW_STUDENT", allowScoped = true)
  public String newStudent(
      Authentication authentication,
      @RequestParam(value = "id", required = false) Integer id,
      Model model) {
    return studentFormPage(authentication, model, id != null, id);
  }

  @GetMapping(value = "/students/{id}/edit", produces = MediaType.TEXT_HTML_VALUE)
  @RequiresPermission(value = "EDIT_STUDENT", allowScoped = true)
  public String editStudent(Authentication authentication, @PathVariable Integer id, Model model) {
    return studentFormPage(authentication, model, true, id);
  }

  @GetMapping(value = "/students/{id}/view", produces = MediaType.TEXT_HTML_VALUE)
  @RequiresPermission(value = "VIEW_STUDENT", allowScoped = true)
  public String viewStudent(Authentication authentication, @PathVariable Integer id, Model model) {
    if (authentication == null || !authentication.isAuthenticated()
        || authentication instanceof AnonymousAuthenticationToken) return "redirect:/login";
    model.addAttribute("studentId", id);
    model.addAttribute("pageTitle", "Student Profile");
    model.addAttribute("pageSubtitle", "Student record and enrollment details");
    return "product/students/student-details";
  }

  @GetMapping(value = "/students/detail/{id}", produces = MediaType.TEXT_HTML_VALUE)
  @RequiresPermission(value = "VIEW_STUDENT", allowScoped = true)
  public String flutterStudentDetail(Authentication authentication, @PathVariable Integer id, Model model) {
    return viewStudent(authentication, id, model);
  }

  @GetMapping(value = "/students/detail", produces = MediaType.TEXT_HTML_VALUE)
  @RequiresPermission(value = "VIEW_STUDENT", allowScoped = true)
  public String flutterStudentDetailByQuery(
      Authentication authentication, @RequestParam Integer id, Model model) {
    return viewStudent(authentication, id, model);
  }

  /** Supplies only empty form defaults; the page loads classes and student data from JSON APIs. */
  private String studentFormPage(Authentication authentication, Model model, boolean editing, Integer studentId) {
    if (authentication == null || !authentication.isAuthenticated()
        || authentication instanceof AnonymousAuthenticationToken) return "redirect:/login";
    model.addAttribute("editing", editing);
    model.addAttribute("studentId", studentId);
    model.addAttribute("student", null);
    model.addAttribute("classes", List.of());
    model.addAttribute("extraFields", Map.of());
    model.addAttribute("today", LocalDate.now());
    model.addAttribute("defaultDob", "");
    model.addAttribute("sessionStartYear", LocalDate.now().getYear());
    model.addAttribute("sessionEndYear", LocalDate.now().getYear() + 1);
    model.addAttribute("pageTitle", editing ? "Edit student" : "Add student");
    model.addAttribute("pageSubtitle", editing ? "Update student information and enrollment details."
        : "Create a student record with contact, guardian, and enrollment information.");
    return "product/students/student-form";
  }

  @GetMapping(value = "/teachers", produces = MediaType.TEXT_HTML_VALUE)
  public String teachers(Authentication authentication, Model model) {
    return teacherController.teachersPage(authentication, model);
  }

  @GetMapping(value = "/subjects/manage", produces = MediaType.TEXT_HTML_VALUE)
  public String subjects(Authentication authentication,
      @RequestParam(required = false) Integer classId, Model model) {
    return subjectController.subjects(authentication, classId, model);
  }

  @GetMapping(value = "/subjects/manage/export", produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
  public org.springframework.http.ResponseEntity<byte[]> exportSubjects(
      Authentication authentication,
      @RequestParam(required = false) Integer classId,
      @RequestParam(required = false) Integer teacherId,
      @RequestParam(required = false) String search) throws IOException {
    return subjectController.exportSubjects(authentication, classId, teacherId, search);
  }

  @GetMapping(value = "/teacher-leaves", produces = MediaType.TEXT_HTML_VALUE)
  public String teacherLeaves(Authentication authentication, Model model) {
    return teacherLeaveController.page(authentication, model);
  }

  @GetMapping(value = "/attendance", produces = MediaType.TEXT_HTML_VALUE)
  public String attendance(Authentication authentication, Model model) {
    return attendancePage(authentication, "attendance-class", model);
  }

  @GetMapping(value = "/attendance/class", produces = MediaType.TEXT_HTML_VALUE)
  public String classAttendance(Authentication authentication, Model model) {
    return attendancePage(authentication, "attendance-class", model);
  }

  @GetMapping(value = "/attendance/subject", produces = MediaType.TEXT_HTML_VALUE)
  public String subjectAttendance(Authentication authentication, Model model) {
    return attendancePage(authentication, "attendance-subject", model);
  }

  @GetMapping(value = "/attendance/reports", produces = MediaType.TEXT_HTML_VALUE)
  public String attendanceReports(Authentication authentication, Model model) {
    return attendancePage(authentication, "attendance-reports", model);
  }

  @GetMapping(value = "/class-attendance", produces = MediaType.TEXT_HTML_VALUE)
  public String legacyClassAttendance(Authentication authentication, Model model) {
    return attendancePage(authentication, "attendance-class", model);
  }

  @GetMapping(value = "/subject-attendance", produces = MediaType.TEXT_HTML_VALUE)
  public String legacySubjectAttendance(Authentication authentication, Model model) {
    return attendancePage(authentication, "attendance-subject", model);
  }

  @GetMapping(value = {"/timetable", "/timetable/class", "/lecture-timetable"}, produces = MediaType.TEXT_HTML_VALUE)
  public String timetable(Authentication authentication) {
    return authenticatedPage(authentication, "product/timetable/calendar");
  }

  @GetMapping(value = {"/students/import-export", "/students/move-shift", "/students/electives"},
      produces = MediaType.TEXT_HTML_VALUE)
  @RequiresPermission(value = "VIEW_STUDENT", allowScoped = true)
  public String studentTools(HttpServletRequest request, Model model) {
    String path = request.getRequestURI();
    String mode = path.substring(path.lastIndexOf('/') + 1);
    String title = switch (mode) {
      case "import-export" -> "Student import and export";
      case "move-shift" -> "Move students between classes";
      default -> "Elective subject enrollment";
    };
    model.addAttribute("toolMode", mode);
    model.addAttribute("pageTitle", title);
    model.addAttribute("pageSubtitle", "Manage student records with the school data service.");
    model.addAttribute("activeNav", switch (mode) {
      case "import-export" -> "students-import";
      case "move-shift" -> "students-move";
      default -> "students-electives";
    });
    return "product/students/student-tools";
  }

  private String authenticatedPage(Authentication authentication, String view) {
    return authentication == null || !authentication.isAuthenticated()
        || authentication instanceof AnonymousAuthenticationToken ? "redirect:/login" : view;
  }

  private String attendancePage(Authentication authentication, String activeNav, Model model) {
    if (authentication == null || !authentication.isAuthenticated()
        || authentication instanceof AnonymousAuthenticationToken) return "redirect:/login";
    model.addAttribute("activeNav", activeNav);
    return "product/attendance/class-attendance";
  }

  @GetMapping(value = {
      "/homework", "/study-materials", "/syllabus", "/syllabus-library", "/syllabus-library/assignments",
      "/my-syllabus", "/lesson-plans", "/exams", "/events", "/academic-planner", "/academic-planner/list",
      "/academic-planner/form", "/academic-planner/detail", "/holidays",
      "/admissions", "/enquiries", "/fees", "/fee", "/fee/fee-structures", "/fee/assign", "/fee/collection",
      "/reports", "/history", "/team", "/access-control", "/profile", "/settings", "/billing",
      "/skills", "/online-tests", "/templates", "/templates/report-cards", "/templates/certificates",
      "/templates/id-cards", "/templates/leaving-certificates", "/templates/bonafide",
      "/templates/generated", "/templates/report-cards/reportcards", "/templates/report-cards/lms-generation",
      "/templates/id-cards/generate", "/templates/leaving-certificates/generate",
      "/templates/bonafide/generate", "/templates/certificates/generate",
      "/transport/live", "/transport/routes", "/transport/routes/form", "/transport/routes/detail",
      "/transport/vehicles", "/transport/trips", "/transport/trips/detail", "/transport/students",
      "/transport/my-bus", "/organization/academic-year", "/organization/migration",
      "/organization", "/organization/organization-page", "/organization/configs"
  }, produces = MediaType.TEXT_HTML_VALUE)
  public String modulePage(HttpServletRequest request, Model model) {
    return modulePageController.modulePage(request, model);
  }

  @GetMapping(value = {"/configs", "/academic-years", "/migration"}, produces = MediaType.TEXT_HTML_VALUE)
  public String administrationAlias(HttpServletRequest request) {
    return "redirect:" + switch (request.getServletPath()) {
      case "/academic-years" -> "/organization/academic-year";
      case "/migration" -> "/organization/migration";
      default -> "/organization/configs";
    };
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

  @GetMapping(value = "/lesson-plans/form", produces = MediaType.TEXT_HTML_VALUE)
  public String lessonPlanForm(
      @RequestParam(required = false) Integer id,
      @RequestParam(defaultValue = "false") boolean embedded,
      Model model) {
    model.addAttribute("pageTitle", id == null ? "Create lesson plan" : "Edit lesson plan");
    model.addAttribute("pageSubtitle", "Plan a lesson, add teaching content, and connect it to your timetable.");
    model.addAttribute("activeNav", "lesson-plans");
    model.addAttribute("lessonPlanId", id);
    model.addAttribute("embedded", embedded);
    return "product/lesson-plans/lesson-plan-form";
  }

  @GetMapping(value = "/homework/detail/{id}", produces = MediaType.TEXT_HTML_VALUE)
  public String homeworkDetail(@PathVariable Integer id, Model model) {
    model.addAttribute("pageTitle", "Homework submissions");
    model.addAttribute("pageSubtitle", "Review each student’s submission and grading status.");
    model.addAttribute("activeNav", "homework");
    model.addAttribute("homeworkId", id);
    return "product/homework/homework-detail";
  }

  @GetMapping(value = "/exams/{id}/results", produces = MediaType.TEXT_HTML_VALUE)
  public String examResults(@PathVariable Integer id, Model model) {
    model.addAttribute("pageTitle", "Exam result entry");
    model.addAttribute("pageSubtitle", "Enter and review marks for each student.");
    model.addAttribute("activeNav", "exams");
    model.addAttribute("examId", id);
    return "product/exams/exam-results";
  }

  @GetMapping(value = "/skills/{id}/results", produces = MediaType.TEXT_HTML_VALUE)
  public String skillResults(@PathVariable Integer id, Model model) {
    model.addAttribute("pageTitle", "Skill results");
    model.addAttribute("pageSubtitle", "Enter and review results for each student.");
    model.addAttribute("activeNav", "skills");
    model.addAttribute("skillId", id);
    return "product/skills/skill-results";
  }

  @GetMapping(value = "/public/online-test/{publicToken}/take", produces = MediaType.TEXT_HTML_VALUE)
  public String takeOnlineTest(@PathVariable String publicToken, Model model) {
    model.addAttribute("publicToken", publicToken);
    return "product/online-tests/online-test-take";
  }

  @GetMapping(value = "/events/new", produces = MediaType.TEXT_HTML_VALUE)
  public String newEvent(Model model) {
    model.addAttribute("pageTitle", "Create event or announcement");
    model.addAttribute("pageSubtitle", "Compose a message and choose its audience.");
    model.addAttribute("activeNav", "events");
    model.addAttribute("eventId", null);
    return "product/events/event-form";
  }

  @GetMapping(value = "/events/{id}/edit", produces = MediaType.TEXT_HTML_VALUE)
  public String editEvent(@PathVariable Integer id, Model model) {
    model.addAttribute("pageTitle", "Edit event or announcement");
    model.addAttribute("pageSubtitle", "Update the message, dates, and audience.");
    model.addAttribute("activeNav", "events");
    model.addAttribute("eventId", id);
    return "product/events/event-form";
  }

  @GetMapping(value = "/events/{id}", produces = MediaType.TEXT_HTML_VALUE)
  public String eventDetail(@PathVariable Integer id, Model model) {
    model.addAttribute("pageTitle", "Event or announcement details");
    model.addAttribute("pageSubtitle", "Review the published message and event information.");
    model.addAttribute("activeNav", "events");
    model.addAttribute("eventId", id);
    return "product/events/event-detail";
  }

  @GetMapping(value = "/public/enquiry/{publicToken}/form", produces = MediaType.TEXT_HTML_VALUE)
  public String publicEnquiry(@PathVariable String publicToken, Model model) {
    return publicPageController.enquiryForm(publicToken, model);
  }

  @GetMapping(value = "/public/admission/{publicToken}/form", produces = MediaType.TEXT_HTML_VALUE)
  public String publicAdmission(@PathVariable String publicToken, Model model) {
    return publicPageController.admissionForm(publicToken, model);
  }

  @GetMapping(value = "/public/verify/{token}", produces = MediaType.TEXT_HTML_VALUE)
  public String publicVerification(@PathVariable String token, Model model, HttpServletResponse response) {
    return publicPageController.verifyDocument(token, model, response);
  }

  @RequestMapping(value = "/error", produces = MediaType.TEXT_HTML_VALUE)
  public String error(HttpServletRequest request, Model model) {
    return productErrorController.error(request, model);
  }

  /**
   * Converts a token returned by the existing auth API into a server-side web
   * session.
   */
  @PostMapping(value = {"/session", "/product/session"}, consumes = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  public SessionResponse createSession(
      @Valid @RequestBody SessionRequest sessionRequest,
      HttpServletRequest request,
      HttpServletResponse response) {
    establishSession(sessionRequest.token(), request, response);
    if (sessionRequest.rememberMe()) {
      request.getSession(false).setMaxInactiveInterval(60 * 60 * 24 * 30);
      response.addHeader("Set-Cookie", ResponseCookie.from("JSESSIONID", request.getSession(false).getId())
          .httpOnly(true).secure(request.isSecure()).sameSite("Lax").path("/")
          .maxAge(java.time.Duration.ofDays(30)).build().toString());
    }
    return new SessionResponse(true, "/dashboard");
  }

  @PostMapping({"/logout", "/product/logout"})
  public String logout(HttpServletRequest request, HttpServletResponse response) {
    SecurityContextHolder.clearContext();
    HttpSession session = request.getSession(false);
    if (session != null)
      session.invalidate();
    productSecurityContextRepository.saveContext(
        SecurityContextHolder.createEmptyContext(), request, response);
    return "redirect:/login";
  }

  private void establishSession(
      String accessToken, HttpServletRequest request, HttpServletResponse response) {
    Jwt jwt = jwtDecoder.decode(accessToken);
    Authentication authentication = new JwtAuthenticationToken(jwt, List.of(), jwt.getSubject());
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(authentication);
    SecurityContextHolder.setContext(context);
    HttpSession session = request.getSession(true);
    session.setAttribute(
        org.springframework.security.web.context.HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
        context);
    productSecurityContextRepository.saveContext(context, request, response);
  }

  public record SessionRequest(
      @NotBlank String token,
      @com.fasterxml.jackson.annotation.JsonProperty("remember_me") boolean rememberMe) {
  }

  public record SessionResponse(boolean success, String redirect) {
  }
}
