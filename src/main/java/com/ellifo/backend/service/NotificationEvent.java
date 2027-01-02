package com.ellifo.backend.service;

import java.util.List;

public record NotificationEvent(
    String type,
    Integer organizationId,
    Integer sentBy,
    Integer referenceId,
    String title,
    String body,
    String recipientMode,
    List<Integer> recipientIds,
    List<Integer> standardIds,
    List<Integer> targetAudience,
    Integer academicYearId,
    Integer subjectId) {
  public static NotificationEvent of(
      String type, Integer organizationId, Integer sentBy, Integer referenceId,
      String title, String body, String recipientMode,
      List<Integer> recipientIds, List<Integer> standardIds, List<Integer> targetAudience,
      Integer academicYearId) {
    return new NotificationEvent(type, organizationId, sentBy, referenceId, title, body,
        recipientMode, recipientIds == null ? List.of() : recipientIds,
        standardIds == null ? List.of() : standardIds,
        targetAudience == null ? List.of() : targetAudience,
        academicYearId, null);
  }

  public NotificationEvent withSubject(Integer subjectId) {
    return new NotificationEvent(type, organizationId, sentBy, referenceId, title, body,
        recipientMode, recipientIds, standardIds, targetAudience, academicYearId, subjectId);
  }
}
