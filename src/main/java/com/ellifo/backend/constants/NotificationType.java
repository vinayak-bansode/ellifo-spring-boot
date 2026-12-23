package com.ellifo.backend.constants;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum NotificationType {
  ACADEMIC_PLANNER("academic_planner"), ATTENDANCE("attendance"), HOMEWORK("homework"),
  EXAM("exam"), TIMETABLE("timetable"), ENQUIRY("enquiry"), ADMISSION("admission"),
  GENERAL("general");
  private final String value;
  NotificationType(String value) { this.value = value; }
  @JsonValue public String value() { return value; }

  @JsonCreator
  public static NotificationType fromValue(String value) {
    for (NotificationType type : values())
      if (type.value.equalsIgnoreCase(value)) return type;
    throw new IllegalArgumentException("Invalid notification type");
  }
}
