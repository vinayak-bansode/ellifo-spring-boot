package com.ellifo.backend.security;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** One permission policy for product navigation and page actions. API checks remain authoritative. */
public final class ProductUiAccess {
  private final PermissionEvaluator evaluator;
  private final Authentication authentication;
  private final String role;

  public ProductUiAccess(PermissionEvaluator evaluator, Authentication authentication) {
    this.evaluator = evaluator;
    this.authentication = authentication;
    this.role = authentication instanceof JwtAuthenticationToken jwt
        ? String.valueOf(jwt.getToken().getClaimAsString("role")) : "";
  }

  public boolean restricted() {
    return "STUDENT".equalsIgnoreCase(role) || "PARENT".equalsIgnoreCase(role);
  }

  public boolean student() {
    return "STUDENT".equalsIgnoreCase(role);
  }

  public boolean allows(String permission) {
    if (authentication == null || !authentication.isAuthenticated()) return false;
    if (restricted() && !permission.startsWith("VIEW_") && !permission.equals("SUBMIT_HOMEWORK")) return false;
    return evaluator.allows(authentication, permission, true);
  }

  public boolean route(String path) {
    if (path == null) return false;
    path = path.split("\\?", 2)[0];
    if (path.equals("/profile") || path.equals("/settings") || path.equals("/dashboard")
        ) return true;
    if (path.equals("/access-control")) return "ADMIN".equalsIgnoreCase(role);
    if (path.equals("/my-syllabus") || path.equals("/transport/my-bus")) return true;
    if (restricted() && (path.equals("/fees") || path.equals("/fee"))) return false;
    if (restricted() && (path.startsWith("/templates") || path.equals("/reports")
        || path.startsWith("/organization") || path.startsWith("/enquiries")
        || path.startsWith("/admissions") || path.startsWith("/students/import")
        || path.startsWith("/students/move") || path.startsWith("/students/electives")
        || path.startsWith("/attendance/"))) return false;
    if (restricted() && path.startsWith("/transport/")) return false;
    String entity = entity(path);
    if (entity == null) return false;
    String action = "VIEW";
    if (path.equals("/fee/assign")) return !restricted() && allows("ASSIGN_FEE");
    if (path.equals("/fee/fee-structures")) return !restricted() && allows("VIEW_FEE");
    if (path.equals("/students/import-export")) action = "ADD";
    if (path.equals("/students/move-shift") || path.equals("/students/electives")) action = "EDIT";
    return allows(action + "_" + entity);
  }

  /** Shared by direct page requests and the browser's navigation check. */
  public String pageDenial(String path, boolean hasId) {
    String entity = entity(path);
    if (entity == null && !path.equals("/access-control")) return null;
    if (!route(path)) return "You do not have access to this page.";
    if (entity != null && (path.endsWith("/new") || path.endsWith("/form") || path.endsWith("/edit"))) {
      String action = path.endsWith("/edit") || hasId ? "EDIT" : "ADD";
      if (!allows(action + "_" + entity)) return "You do not have permission to change these records.";
    }
    return null;
  }

  public static String entity(String path) {
    if (path.startsWith("/students/electives")) return "SUBJECT";
    String root = path.replaceFirst("^/", "").split("/", 2)[0];
    return switch (root) {
      case "dashboard" -> "DASHBOARD";
      case "classes" -> "STANDARD";
      case "subjects" -> "SUBJECT";
      case "teachers", "team" -> "USER";
      case "teacher-leaves" -> "TEACHER_LEAVE";
      case "students" -> "STUDENT";
      case "attendance" -> "ATTENDANCE";
      case "timetable", "lecture-timetable" -> "TIMETABLE";
      case "homework" -> "HOMEWORK";
      case "study-materials" -> "STUDY_MATERIAL";
      case "lesson-plans" -> "LESSON_PLAN";
      case "syllabus", "syllabus-library" -> "SYLLABUS";
      case "exams" -> "EXAM";
      case "online-tests" -> "ONLINE_TEST";
      case "skills" -> "SKILL";
      case "events", "holidays", "academic-planner", "announcements" -> "EVENT";
      case "enquiries" -> "ENQUIRY";
      case "admissions" -> "ADMISSION";
      case "fees", "fee" -> "FEE";
      case "transport" -> "TRANSPORT";
      case "templates" -> path.equals("/templates/generated") ? "DOCUMENT" : "DOC_TEMPLATE";
      case "reports" -> "REPORTS";
      case "organization" -> path.endsWith("/academic-year") ? "ACADEMIC_YEAR"
          : path.endsWith("/migration") ? "MIGRATION_HISTORY"
          : path.endsWith("/configs") ? "ORG_CONFIG" : "ORGANIZATION";
      default -> null;
    };
  }

  public Map<String, Boolean> grants() {
    Map<String, Boolean> grants = new LinkedHashMap<>();
    for (String entity : new String[] {"STANDARD", "SUBJECT", "USER", "TEACHER", "STUDENT",
        "ATTENDANCE", "TIMETABLE", "HOMEWORK", "STUDY_MATERIAL", "LESSON_PLAN", "SYLLABUS",
        "EXAM", "EXAM_RESULT", "ONLINE_TEST", "SKILL", "EVENT", "ENQUIRY", "ADMISSION", "FEE",
        "TRANSPORT", "DOCUMENT", "DOC_TEMPLATE", "REPORTS", "ORGANIZATION", "ACADEMIC_YEAR",
        "MIGRATION_HISTORY", "ORG_CONFIG", "TEACHER_LEAVE", "TEACHER_ASSIGNMENT", "NOTIFICATION", "PDF"}) {
      for (String action : new String[] {"VIEW", "ADD", "CREATE", "EDIT", "DELETE", "MANAGE",
          "SUBMIT", "GRADE", "PUBLISH", "RECORD", "SEND", "ASSIGN", "COLLECT", "GENERATE", "DOWNLOAD", "APPROVE", "APPLY"}) {
        String permission = action + "_" + entity;
        grants.put(permission, allows(permission));
      }
    }
    grants.put("RECORD_LESSON_PLAN_COVERAGE", allows("RECORD_LESSON_PLAN_COVERAGE"));
    grants.put("MANAGE_SYLLABUS_MAPPING", allows("MANAGE_SYLLABUS_MAPPING"));
    return grants;
  }
}
