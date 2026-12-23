package com.ellifo.backend.dto;

import com.ellifo.backend.constants.MessageChannel;
import lombok.Data;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.web.bind.annotation.BindParam;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Data
public class MessageTemplateRequestDto {
  @NotNull(groups = Create.class) private MessageChannel channel;
  @NotBlank(groups = Create.class) @Size(max = 150, groups = Create.class) private String name;
  @Size(max = 255, groups = Create.class) private String subject;
  @NotBlank(groups = Create.class) private String body;
  @JsonProperty("is_active") @BindParam("is_active") private Boolean active;

  public interface Create {}
}
