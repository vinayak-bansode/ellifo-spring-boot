package com.ellifo.backend.dto;
import com.ellifo.backend.constants.NotificationTargetType;
import com.ellifo.backend.constants.NotificationType;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Map;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
public record NotificationSendRequestDto(@NotBlank String title,@NotBlank String body,
    @NotNull NotificationType type,
    @NotNull @JsonProperty("target_type") NotificationTargetType targetType,@JsonProperty("target_id") Integer targetId,
    @JsonProperty("reference_id") Integer referenceId,@JsonProperty("extra_data") Map<String,Object> extraData) {
  public NotificationSendRequestDto {
    type = type == null ? NotificationType.GENERAL : type;
    targetType = targetType == null ? NotificationTargetType.ORGANIZATION : targetType;
  }
}
