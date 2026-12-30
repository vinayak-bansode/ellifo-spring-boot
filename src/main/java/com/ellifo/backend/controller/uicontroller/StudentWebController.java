package com.ellifo.backend.controller.uicontroller;

import com.ellifo.backend.dto.StandardResponseDto;
import com.ellifo.backend.security.PermissionEvaluator;
import com.ellifo.backend.security.RequiresPermission;
import com.ellifo.backend.service.CurrentUserService;
import com.ellifo.backend.service.StandardService;
import com.ellifo.backend.service.StudentService;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

/**
 * Controller handling all student management UI page entry points.
 * Interacts directly with domain services without controller dependencies.
 */
@Controller
@RequiredArgsConstructor
public class StudentWebController {

  private final StudentService studentService;
  private final StandardService standardService;
  private final PermissionEvaluator permissionEvaluator;
  private final CurrentUserService currentUserService;

  @GetMapping(value = "/students", produces = MediaType.TEXT_HTML_VALUE)
  @RequiresPermission(value = "VIEW_STUDENT", allowScoped = true)
  public String students(Authentication authentication, Model model) {
    if (authentication == null || !authentication.isAuthenticated()) return "redirect:/login";
    Integer userId = Integer.valueOf(authentication.getName());
    model.addAttribute("pageTitle", "Students Directory");
    model.addAttribute("pageSubtitle", "Manage students, admissions, and class transfers");
    List<StandardResponseDto> classes = standardService.listForUser(userId).data();
    model.addAttribute("classes", classes);
    model.addAttribute("students", studentService.listByOrganization(currentUserService.organizationId(), authentication, null, null, null, null, null).data());
    model.addAttribute("canViewStudents", permissionEvaluator.allows(authentication, "VIEW_STUDENT", true));
    model.addAttribute("canAddStudent", permissionEvaluator.allows(authentication, "ADD_STUDENT", true));
    model.addAttribute("canEditStudent", permissionEvaluator.allows(authentication, "EDIT_STUDENT", true));
    model.addAttribute("canDeleteStudent", permissionEvaluator.allows(authentication, "DELETE_STUDENT", false));
    model.addAttribute("canImportStudents", permissionEvaluator.allows(authentication, "ADD_STUDENT", false));
    model.addAttribute("canExportStudents", permissionEvaluator.allows(authentication, "VIEW_STUDENT", true));
    model.addAttribute("canMoveStudents", permissionEvaluator.allows(authentication, "EDIT_STUDENT", false));
    model.addAttribute("canManageElectives", permissionEvaluator.allows(authentication, "EDIT_SUBJECT", false));
    return "product/students/students";
  }

  @GetMapping(value = { "/students/new", "/students/form" }, produces = MediaType.TEXT_HTML_VALUE)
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
        || authentication instanceof AnonymousAuthenticationToken)
      return "redirect:/login";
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

  @GetMapping(value = { "/students/import-export", "/students/move-shift",
      "/students/electives" }, produces = MediaType.TEXT_HTML_VALUE)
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

  private String studentFormPage(Authentication authentication, Model model, boolean editing, Integer studentId) {
    if (authentication == null || !authentication.isAuthenticated()
        || authentication instanceof AnonymousAuthenticationToken)
      return "redirect:/login";
    model.addAttribute("editing", editing);
    model.addAttribute("studentId", studentId);
    model.addAttribute("student", editing && studentId != null
        ? studentService.getById(currentUserService.organizationId(), studentId, authentication).data()
        : null);
    model.addAttribute("classes", standardService.listForUser(Integer.valueOf(authentication.getName())).data());
    model.addAttribute("extraFields", editing && studentId != null
        ? java.util.Optional.ofNullable(studentService.getById(currentUserService.organizationId(), studentId, authentication).data().extraData()).orElse(Map.of())
        : Map.of());
    model.addAttribute("today", LocalDate.now());
    model.addAttribute("defaultDob", "");
    model.addAttribute("sessionStartYear", LocalDate.now().getYear());
    model.addAttribute("sessionEndYear", LocalDate.now().getYear() + 1);
    model.addAttribute("pageTitle", editing ? "Edit student" : "Add student");
    model.addAttribute("pageSubtitle", editing ? "Update student information and enrollment details."
        : "Create a student record with contact, guardian, and enrollment information.");
    return "product/students/student-form";
  }
}
