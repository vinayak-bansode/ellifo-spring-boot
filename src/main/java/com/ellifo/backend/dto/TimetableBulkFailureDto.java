package com.ellifo.backend.dto;

import com.ellifo.backend.constants.TimetableDay;
import com.fasterxml.jackson.annotation.JsonProperty;

/** Per-entry failure detail in a bulk timetable response. */
public record TimetableBulkFailureDto(
    Integer index, @JsonProperty("day_of_week") TimetableDay dayOfWeek, String message) {}
