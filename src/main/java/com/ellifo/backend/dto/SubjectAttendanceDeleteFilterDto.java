package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;

public record SubjectAttendanceDeleteFilterDto(
    @JsonProperty("standard_id") Integer standardId,
    @JsonProperty("subject_id") Integer subjectId,
    LocalDate date,
    Integer slot) {}
