package com.ellifo.backend.dto;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
public record AttendanceUpdateRequestDto(@NotNull @JsonProperty("is_present") Boolean present,String reason) {
}
