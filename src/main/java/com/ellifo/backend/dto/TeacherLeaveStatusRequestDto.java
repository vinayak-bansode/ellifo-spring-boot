package com.ellifo.backend.dto;

import com.ellifo.backend.constants.TeacherLeaveStatus;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class TeacherLeaveStatusRequestDto {
  @NotNull private TeacherLeaveStatus status;
  private String rejectionReason;

  @AssertTrue(message = "Status must be APPROVED or REJECTED")
  public boolean isActionStatus() {
    return status == null
        || status == TeacherLeaveStatus.APPROVED
        || status == TeacherLeaveStatus.REJECTED;
  }
}
