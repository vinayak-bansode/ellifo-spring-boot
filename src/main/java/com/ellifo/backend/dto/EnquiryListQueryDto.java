package com.ellifo.backend.dto;

import lombok.Data;

@Data
public class EnquiryListQueryDto {
  private String status;
  private String source;
  private String name;
  private String phone;
  private Integer offset = 0;
  private Integer limit = 25;
}
