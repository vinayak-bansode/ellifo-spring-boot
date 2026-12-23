package com.ellifo.backend.dto;

import com.ellifo.backend.constants.OnlineTestStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class OnlineTestStatusRequestDto {
  @NotNull private OnlineTestStatus status;
}
