package com.ellifo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ellifo.backend.controller.uicontroller.AttendancePageController;
import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.StandardResponseDto;
import com.ellifo.backend.service.CurrentUserService;
import com.ellifo.backend.service.StandardService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.ui.ConcurrentModel;

class AttendancePageControllerTest {
  private final CurrentUserService currentUserService = mock(CurrentUserService.class);
  private final StandardService standardService = mock(StandardService.class);
  private final AttendancePageController controller =
      new AttendancePageController(currentUserService, standardService);

  @Test
  void staffReportsPageUsesAttendanceWorkspaceAndCurrentAcademicYear() {
    when(currentUserService.academicYearId()).thenReturn(12);
    when(standardService.listForUser(42))
        .thenReturn(ApiResponseDto.success(List.<StandardResponseDto>of()));
    ConcurrentModel model = new ConcurrentModel();

    String view = controller.attendanceReportsPage(authentication("ROLE_ADMIN"), model);

    assertThat(view).isEqualTo("product/attendance/class-attendance");
    assertThat(model).containsEntry("attendanceMode", "reports")
        .containsEntry("academicYearId", 12)
        .containsEntry("classes", List.of());
  }

  @Test
  void classAndSubjectRoutesSelectTheirMatchingWorkspaceModes() {
    when(currentUserService.academicYearId()).thenReturn(12);
    when(standardService.listForUser(42))
        .thenReturn(ApiResponseDto.success(List.<StandardResponseDto>of()));
    var auth = authentication("ROLE_TEACHER");

    ConcurrentModel classModel = new ConcurrentModel();
    controller.classAttendancePage(auth, classModel);
    ConcurrentModel subjectModel = new ConcurrentModel();
    controller.subjectAttendancePage(auth, subjectModel);

    assertThat(classModel).containsEntry("attendanceMode", "class");
    assertThat(subjectModel).containsEntry("attendanceMode", "subject");
  }

  @Test
  void studentRoutesShowPersonalAttendanceInsteadOfStaffControls() {
    ConcurrentModel model = new ConcurrentModel();

    String view = controller.subjectAttendancePage(authentication("ROLE_STUDENT"), model);

    assertThat(view).isEqualTo("product/attendance/class-attendance");
    assertThat(model).containsEntry("attendanceMode", "personal")
        .containsEntry("classes", List.of());
  }

  private UsernamePasswordAuthenticationToken authentication(String role) {
    return new UsernamePasswordAuthenticationToken(
        "42", null, List.of(new SimpleGrantedAuthority(role)));
  }
}
