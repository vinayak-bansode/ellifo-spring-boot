package com.ellifo.backend.entity;

import com.ellifo.backend.constants.ContactEnquiryStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Enumerated;
import jakarta.persistence.EnumType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "contact_enquiries")
public class ContactEnquiry {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(nullable = false, length = 150)
  private String name;

  @Column(length = 255)
  private String email;

  @Column(length = 20)
  private String phone;

  @Column(length = 255)
  private String subject;

  @Column(columnDefinition = "TEXT")
  private String message;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "extra_data", columnDefinition = "json")
  private Map<String, Object> extraData;

  @Column(name = "organization_name", length = 200)
  private String organizationName;

  @Column(length = 100)
  private String city;

  @Column(columnDefinition = "TEXT")
  private String address;

  @Column(name = "maps_url", length = 500)
  private String mapsUrl;

  @Column(length = 50)
  private String source = "website";

  @Column(name = "created_by", length = 255)
  private String createdBy;

  @Column
  @Enumerated(EnumType.STRING)
  private ContactEnquiryStatus status = ContactEnquiryStatus.NEW;

  @Column(name = "created_at")
  private Instant createdAt;

  @Column(name = "updated_at")
  private Instant updatedAt;

  @PrePersist
  void onCreate() {
    Instant now = Instant.now();
    createdAt = now;
    updatedAt = now;
  }

  @PreUpdate
  void onUpdate() {
    updatedAt = Instant.now();
  }
}
