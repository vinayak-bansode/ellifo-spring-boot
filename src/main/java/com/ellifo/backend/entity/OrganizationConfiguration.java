package com.ellifo.backend.entity;

import jakarta.persistence.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.Map;
import lombok.Getter;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "organization_configurations")
public class OrganizationConfiguration {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "organization_id", nullable = false)
  private Organization organization;

  @Column(name = "config_type", nullable = false, length = 100)
  private String configType;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "config_data", nullable = false)
  @Getter(AccessLevel.NONE)
  @Setter(AccessLevel.NONE)
  private JsonNode configData;

  private static final ObjectMapper JSON = new ObjectMapper();

  @SuppressWarnings("unchecked")
  public Map<String, Object> getConfigData() {
    if (configData != null && configData.isObject())
      return JSON.convertValue(configData, new com.fasterxml.jackson.core.type.TypeReference<>() {});
    if (configData != null && configData.isArray())
      return Map.of("fields", JSON.convertValue(configData, java.util.List.class));
    return null;
  }

  public JsonNode getRawConfigData() { return configData; }

  public void setConfigData(Object value) {
    configData = value == null ? null : value instanceof JsonNode node ? node : JSON.valueToTree(value);
  }

  @Column(columnDefinition = "TEXT")
  private String description;

  @Column(name = "is_active", nullable = false)
  private boolean active = true;

  @Column(name = "created_by")
  private Integer createdBy;

  @Column(name = "updated_by")
  private Integer updatedBy;

  @Column(name = "created_at")
  private Instant createdAt;

  @Column(name = "updated_at")
  private Instant updatedAt;
}
