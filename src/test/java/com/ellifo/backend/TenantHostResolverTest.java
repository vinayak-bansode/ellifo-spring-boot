package com.ellifo.backend;

import static org.assertj.core.api.Assertions.assertThat;

import com.ellifo.backend.controller.uicontroller.TenantHostResolver;
import org.junit.jupiter.api.Test;

class TenantHostResolverTest {
  private final TenantHostResolver resolver = new TenantHostResolver("localhost");

  @Test
  void extractsOneSchoolSlugFromLocalWildcardHost() {
    assertThat(resolver.tenantSlug("aps.localhost")).contains("aps");
    assertThat(resolver.tenantSlug("north-campus.localhost")).contains("north-campus");
    assertThat(resolver.tenantSlug("localhost")).isEmpty();
    assertThat(resolver.tenantSlug("one.two.localhost")).isEmpty();
    assertThat(resolver.tenantSlug("localhost")).isEmpty();
  }
}
