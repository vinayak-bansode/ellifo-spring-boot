package com.ellifo.backend.constants;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum NotificationTargetType {
  ORGANIZATION("org"), CLASS("class"), SUBJECT("subject"), USER("user");
  private final String value;
  NotificationTargetType(String value) { this.value = value; }
  @JsonValue public String value() { return value; }

  @JsonCreator
  public static NotificationTargetType fromValue(String value) {
    for (NotificationTargetType type : values())
      if (type.value.equalsIgnoreCase(value)) return type;
    throw new IllegalArgumentException("Invalid notification target type");
  }
}
