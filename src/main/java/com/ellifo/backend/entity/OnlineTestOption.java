package com.ellifo.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "online_test_options")
public class OnlineTestOption {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @Column(name = "question_id", nullable = false)
  private Integer questionId;

  @Column(name = "option_text", nullable = false, columnDefinition = "TEXT")
  private String optionText;

  @Column(name = "is_correct", nullable = false)
  private boolean correct;

  @Column(name = "order_index", nullable = false)
  private Integer orderIndex = 0;

  @Column(name = "created_at")
  private Instant createdAt;

  @Column(name = "updated_at")
  private Instant updatedAt;
}
