package com.ellifo.backend.dto;

import lombok.Data;
import org.springframework.web.bind.annotation.BindParam;

@Data
public class OrganizationConfigurationListQueryDto {
  @BindParam("config_type") private String configType;
  @BindParam("is_active") private Boolean active;
}
