package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import lombok.Data;

@Data
public class TeacherRequestDto {
  private String gender;
  private String address;
  @JsonProperty("date_of_birth") private LocalDate dateOfBirth;
  @JsonProperty("joining_date") private LocalDate joiningDate;
  @JsonProperty("is_active") private Boolean active;
  @JsonProperty("exit_date") private LocalDate exitDate;
  @JsonProperty("replacement_user_id") private Integer replacementUserId;
  private String reason;
}
