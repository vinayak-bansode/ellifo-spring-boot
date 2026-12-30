package com.ellifo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.ellifo.backend.controller.PublicPageController;
import com.ellifo.backend.controller.StandardController;
import com.ellifo.backend.controller.StudentController;
import com.ellifo.backend.controller.SubjectController;
import com.ellifo.backend.controller.TeacherController;
import com.ellifo.backend.controller.TeacherLeaveController;
import com.ellifo.backend.controller.uicontroller.ProductController;
import com.ellifo.backend.controller.uicontroller.ProductErrorController;
import com.ellifo.backend.controller.uicontroller.ProductModulePageController;
import com.ellifo.backend.controller.uicontroller.WebsiteUiController;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.ui.Model;
import org.springframework.ui.ConcurrentModel;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.oauth2.jwt.JwtDecoder;

class ProductControllerPageRouteTest {
  private final WebsiteUiController website = mock(WebsiteUiController.class);
  private final StandardController standards = mock(StandardController.class);
  private final StudentController students = mock(StudentController.class);
  private final TeacherController teachers = mock(TeacherController.class);
  private final SubjectController subjects = mock(SubjectController.class);
  private final TeacherLeaveController teacherLeaves = mock(TeacherLeaveController.class);
  private final PublicPageController publicPages = mock(PublicPageController.class);
  private final ProductController controller = new ProductController(
      mock(JwtDecoder.class), mock(SecurityContextRepository.class), website,
      mock(ProductModulePageController.class), mock(ProductErrorController.class), standards,
      students, teachers, subjects, teacherLeaves, publicPages);

  @Test
  void attendanceAndTimetableRoutesOnlySelectTheirPageTemplates() {
    Authentication authentication = new UsernamePasswordAuthenticationToken(
        "42", "", List.of());

    Model model = new ConcurrentModel();
    assertThat(controller.attendance(authentication, model)).isEqualTo("product/attendance/class-attendance");
    assertThat(controller.classAttendance(authentication, model)).isEqualTo("product/attendance/class-attendance");
    assertThat(controller.subjectAttendance(authentication, model)).isEqualTo("product/attendance/class-attendance");
    assertThat(controller.attendanceReports(authentication, model)).isEqualTo("product/attendance/class-attendance");
    assertThat(controller.legacyClassAttendance(authentication, model)).isEqualTo("product/attendance/class-attendance");
    assertThat(controller.legacySubjectAttendance(authentication, model)).isEqualTo("product/attendance/class-attendance");
    assertThat(controller.timetable(authentication)).isEqualTo("product/timetable/calendar");

    verifyNoInteractions(website, standards, students, teachers, subjects, teacherLeaves, publicPages);
  }

  @Test
  void studentCreateEditAndDetailRoutesRenderTemplatesWithoutCallingRestControllerPageMethods() {
    Authentication authentication = new UsernamePasswordAuthenticationToken("42", "", List.of());

    assertThat(controller.newStudent(authentication, null, new ConcurrentModel()))
        .isEqualTo("product/students/student-form");
    assertThat(controller.editStudent(authentication, 73, new ConcurrentModel()))
        .isEqualTo("product/students/student-form");
    assertThat(controller.viewStudent(authentication, 73, new ConcurrentModel()))
        .isEqualTo("product/students/student-details");

    verifyNoInteractions(students);
  }

  @Test
  void flutterStudentFormAndDetailRoutesResolveToTheirExistingTemplates() {
    Authentication authentication = new UsernamePasswordAuthenticationToken("42", "", List.of());
    ConcurrentModel createModel = new ConcurrentModel();
    assertThat(controller.newStudent(authentication, null, createModel)).isEqualTo("product/students/student-form");
    assertThat(createModel.getAttribute("editing")).isEqualTo(false);
    ConcurrentModel editModel = new ConcurrentModel();
    assertThat(controller.newStudent(authentication, 73, editModel)).isEqualTo("product/students/student-form");
    assertThat(editModel.getAttribute("studentId")).isEqualTo(73);
    assertThat(controller.flutterStudentDetail(authentication, 73, new ConcurrentModel()))
        .isEqualTo("product/students/student-details");
    assertThat(controller.flutterStudentDetailByQuery(authentication, 73, new ConcurrentModel()))
        .isEqualTo("product/students/student-details");
    verifyNoInteractions(students);
  }

  @Test
  void studentToolRoutesSelectTheImportMoveAndElectiveScreenModes() {
    for (var entry : List.of(
        java.util.Map.entry("/students/import-export", "import-export"),
        java.util.Map.entry("/students/move-shift", "move-shift"),
        java.util.Map.entry("/students/electives", "electives"))) {
      MockHttpServletRequest request = new MockHttpServletRequest();
      request.setRequestURI(entry.getKey());
      ConcurrentModel model = new ConcurrentModel();

      assertThat(controller.studentTools(request, model)).isEqualTo("product/students/student-tools");
      assertThat(model.getAttribute("toolMode")).isEqualTo(entry.getValue());
      String expectedNav = switch (entry.getValue()) {
        case "import-export" -> "students-import";
        case "move-shift" -> "students-move";
        default -> "students-electives";
      };
      assertThat(model.getAttribute("activeNav")).isEqualTo(expectedNav);
    }
  }

  @Test
  void moduleRoutesResolveToPageSpecificTemplates() {
    ProductModulePageController modules = new ProductModulePageController();
    for (String path : List.of(
        "/syllabus-library/assignments", "/academic-planner", "/academic-planner/list",
        "/academic-planner/form", "/academic-planner/detail", "/fee", "/organization")) {
      MockHttpServletRequest request = new MockHttpServletRequest();
      request.setRequestURI(path);
      ConcurrentModel model = new ConcurrentModel();

      String pageKey = path.substring(1).replace('/', '-');
      assertThat(modules.modulePage(request, model)).isEqualTo("product/" + pageKey + "/" + pageKey);
      assertThat(model.getAttribute("moduleApiPath")).isNotNull();
      assertThat(model.getAttribute("moduleUnavailableReason")).isEqualTo("");
    }
  }
  @Test
  void administrationAliasesLeadToImplementedProductPages() {
    for (var entry : java.util.Map.of(
        "/configs", "/organization/configs",
        "/academic-years", "/organization/academic-year",
        "/migration", "/organization/migration").entrySet()) {
      MockHttpServletRequest request = new MockHttpServletRequest();
      request.setServletPath(entry.getKey());
      assertThat(controller.administrationAlias(request)).isEqualTo("redirect:" + entry.getValue());
    }
    ProductModulePageController modules = new ProductModulePageController();
    for (String path : List.of("/organization/organization-page", "/organization/configs",
        "/organization/academic-year", "/organization/migration", "/access-control")) {
      MockHttpServletRequest request = new MockHttpServletRequest();
      request.setRequestURI(path);
      assertThat(modules.modulePage(request, new ConcurrentModel()))
          .isEqualTo("product/" + path.substring(1).replace('/', '-') + "/" + path.substring(1).replace('/', '-'));
    }
  }

}
