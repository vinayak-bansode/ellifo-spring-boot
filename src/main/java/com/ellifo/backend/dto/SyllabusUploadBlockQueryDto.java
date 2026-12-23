package com.ellifo.backend.dto;

import lombok.Data;
import org.springframework.web.bind.annotation.BindParam;

@Data
public class SyllabusUploadBlockQueryDto {
  @BindParam("item_id") private Integer itemId;
  private String purpose = "NOTES";
  private String title;
  private String description;
}
