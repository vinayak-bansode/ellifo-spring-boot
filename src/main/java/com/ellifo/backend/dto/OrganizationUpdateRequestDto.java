package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class OrganizationUpdateRequestDto {
  private String name;
  private String email;
  private String phone;
  private String website;
  private String address;
  private String city;
  private String state;
  private String country;
  @JsonProperty("postal_code") private String postalCode;
  @JsonProperty("organization_type") private String organizationType;
  @JsonProperty("udise_code") private String udiseCode;
  @JsonProperty("affiliation_number") private String affiliationNumber;
  @JsonProperty("gst_number") private String gstNumber;
  @JsonProperty("pan_number") private String panNumber;
  private String description;
}
