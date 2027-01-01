package com.ellifo.backend.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import com.ellifo.backend.service.RolePermissionDefaults;
import com.fasterxml.jackson.databind.ObjectMapper;

class ProductUiAccessTest {
  private ProductUiAccess access(String role, Object... permissions) {
    Jwt jwt = Jwt.withTokenValue("test").header("alg", "none").subject("1")
        .claim("role", role).claim("permissions", List.of(permissions)).build();
    return new ProductUiAccess(new PermissionEvaluator(), new JwtAuthenticationToken(jwt, List.of()));
  }

  @Test
  void studentNavigationMatchesPersonalFlutterMenu() {
    var student = access("STUDENT", "VIEW_STUDENT", "VIEW_STANDARD_STANDARD_LEVEL", "VIEW_ATTENDANCE",
        "VIEW_FEE", "VIEW_HOMEWORK", "SUBMIT_HOMEWORK", "VIEW_EXAM", "VIEW_ONLINE_TEST",
        "VIEW_STUDY_MATERIAL", "VIEW_LESSON_PLAN", "VIEW_EVENT", "VIEW_SUBJECT");
    for (String path : List.of("/dashboard", "/students", "/classes", "/subjects/manage", "/attendance", "/homework",
        "/study-materials", "/lesson-plans", "/events", "/holidays", "/exams", "/online-tests",
        "/my-syllabus", "/fee/collection", "/transport/my-bus"))
      assertThat(student.route(path)).as(path).isTrue();
    for (String path : List.of("/teachers", "/attendance/class", "/attendance/reports",
        "/students/import-export", "/students/move-shift", "/students/electives", "/fee/assign", "/fees",
        "/fee/fee-structures", "/transport/routes", "/templates/generated", "/reports",
        "/organization/configs", "/enquiries", "/admissions", "/access-control"))
      assertThat(student.route(path)).as(path).isFalse();
    assertThat(student.grants()).containsEntry("SUBMIT_HOMEWORK", true)
        .containsEntry("EDIT_HOMEWORK", false).containsEntry("COLLECT_FEE", false);
  }

  @Test
  void studentRoleDefaultsIncludeReadOnlySubjectAccess() {
    assertThat(new RolePermissionDefaults(new ObjectMapper()).forRole("STUDENT"))
        .contains("VIEW_SUBJECT")
        .doesNotContain("ADD_SUBJECT", "EDIT_SUBJECT", "DELETE_SUBJECT");
  }

  @Test
  void teacherDefaultsExposeTeachingPagesAndDenyManagementAndSkills() {
    var defaults = new RolePermissionDefaults(new ObjectMapper());
    var teacher = access("TEACHER", defaults.forRole("TEACHER").toArray());
    for (String path : List.of("/classes", "/students", "/subjects/manage", "/attendance",
        "/homework", "/exams", "/events", "/online-tests", "/study-materials", "/lesson-plans"))
      assertThat(teacher.route(path)).as(path).isTrue();
    for (String path : List.of("/skills", "/skills/1/results", "/access-control", "/organization/configs"))
      assertThat(teacher.route(path)).as(path).isFalse();
    assertThat(access("TEACHER", "VIEW_SKILL").route("/skills")).isTrue();
    for (String role : List.of("ADMIN", "CO_ORDINATOR", "TEACHER", "STUDENT", "PARENT", "DRIVER"))
      assertThat(defaults.forRole(role)).isNotEmpty().allSatisfy(permission ->
          assertThat(permission.toString()).matches("[A-Z][A-Z0-9_]+"));
  }

  @Test
  void readOnlyAndScopedStaffGrantsAreRespected() {
    var teacher = access("TEACHER", Map.of("permission", "VIEW_HOMEWORK_CLASS_SCOPE"),
        "EDIT_HOMEWORK_OWN_SCOPE", "VIEW_STANDARD_SUBJECT_LEVEL", "VIEW_FEE");
    assertThat(teacher.route("/homework")).isTrue();
    assertThat(teacher.route("/classes")).isTrue();
    assertThat(teacher.allows("EDIT_HOMEWORK")).isTrue();
    assertThat(teacher.allows("DELETE_HOMEWORK")).isFalse();
    assertThat(teacher.route("/fee/assign")).isFalse();
    assertThat(teacher.route("/access-control")).isFalse();
  }

  @Test
  void restrictedRolesCannotUseStaffActionsEvenWithLegacyWriteGrants() {
    for (String role : List.of("STUDENT", "PARENT")) {
      var access = access(role, "EDIT_STUDENT", "ADD_HOMEWORK", "COLLECT_FEE", "VIEW_TRANSPORT");
      assertThat(access.restricted()).isTrue();
      assertThat(access.allows("EDIT_STUDENT")).isFalse();
      assertThat(access.allows("ADD_HOMEWORK")).isFalse();
      assertThat(access.allows("COLLECT_FEE")).isFalse();
      assertThat(access.route("/transport/routes")).isFalse();
    }
  }

  @Test
  void administratorKeepsManagementAccessAndMissingSessionDeniesActions() {
    var admin = access("ADMIN");
    assertThat(admin.route("/access-control")).isTrue();
    assertThat(admin.route("/students/import-export")).isTrue();
    assertThat(admin.allows("DELETE_HOMEWORK")).isTrue();
    assertThat(admin.grants()).containsEntry("ADD_TEACHER_ASSIGNMENT", true);
    assertThat(new ProductUiAccess(new PermissionEvaluator(), null).allows("VIEW_HOMEWORK")).isFalse();
  }
}
