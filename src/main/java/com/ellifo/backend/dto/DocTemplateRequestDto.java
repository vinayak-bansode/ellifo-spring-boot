package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import lombok.Data;
import jakarta.validation.constraints.NotBlank;

@Data
public class DocTemplateRequestDto {
  @NotBlank private String title;
  @NotBlank private String type;
  @NotBlank private String category;
  private String description;
  @JsonProperty("image_url") private String imageUrl;
  @JsonProperty("is_favorite") private Boolean favorite;
  @JsonProperty("is_premium") private Boolean premium;
  private String status;
  private List<String> tags;
  @JsonProperty("display_name") private String displayName;
  @JsonProperty("schema_data") private JsonNode schemaData;
}
