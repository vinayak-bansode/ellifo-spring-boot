package com.ellifo.backend.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "users")
public class User extends BaseEntity {
    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(nullable = false, length = 255)
    private String email;

    @JsonIgnore
    @Column(nullable = false, length = 255)
    private String password;

    @Column(length = 20)
    private String phone;

    @Column(name = "user_type", nullable = false, length = 50)
    private String userType = "SCHOOL";

    @Column(name = "organization_id")
    private Integer organizationId;

    @Column(nullable = false, length = 50)
    private String role = "ADMIN";

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "permissions")
    private List<Object> permissions = new ArrayList<>();

    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;

    @Column(name = "is_verified", nullable = false)
    private boolean verified = false;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "must_change_password", nullable = false)
    private boolean mustChangePassword = false;

    @Column(name = "last_login")
    private Instant lastLogin;

    @Column(name = "digital_signature", length = 500)
    private String digitalSignature;

    @Column(name = "fcm_token", length = 500)
    private String fcmToken;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "notification_preferences")
    private Map<String, Object> notificationPreferences;
}
