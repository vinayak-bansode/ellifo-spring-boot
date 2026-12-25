package com.ellifo.backend.controller.uicontroller;

import java.util.Locale;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class TenantHostResolver {
  private final String tenantDomainSuffix;

  public TenantHostResolver(
      @Value("${app.product.tenant-domain-suffix:vb.localhost}") String tenantDomainSuffix) {
    this.tenantDomainSuffix = tenantDomainSuffix.toLowerCase(Locale.ROOT).replaceAll("^\\.+|\\.+$", "");
  }

  public Optional<String> tenantSlug(String hostname) {
    if (hostname == null || hostname.isBlank())
      return Optional.empty();
    String host = hostname.toLowerCase(Locale.ROOT);
    String marker = "." + tenantDomainSuffix;
    if (!host.endsWith(marker))
      return Optional.empty();
    String slug = host.substring(0, host.length() - marker.length());
    if (slug.isBlank() || slug.contains(".") || !slug.matches("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?")) {
      return Optional.empty();
    }
    return Optional.of(slug);
  }

  public String tenantDomainSuffix() {
    return tenantDomainSuffix;
  }
}
