package com.ellifo.backend.dto;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import java.util.List;
import org.junit.jupiter.api.Test;

class RegisterRequestValidationTest {
  @Test
  void schoolCodeAllowsTwoThroughSixCharactersAndInternalHyphens() {
    try (var factory = Validation.buildDefaultValidatorFactory()) {
      var validator = factory.getValidator();
      for (String slug : List.of("ca", "apsc", "abc123", "ab-cd", "a1")) {
        assertThat(validator.validateProperty(school(slug), "slug")).as(slug).isEmpty();
      }
      for (String slug : List.of("", "a", "abcdefg", "-ab", "ab-", "a b", "AB", "a.b")) {
        assertThat(validator.validateProperty(school(slug), "slug")).as(slug).isNotEmpty();
      }
      assertThat(validator.validateProperty(school(null), "slug")).isNotEmpty();
    }
  }

  private RegisterRequest.OrganizationInput school(String slug) {
    return new RegisterRequest.OrganizationInput(
        "Example School", slug, null, null, null, null, null, null, null, null);
  }
}
