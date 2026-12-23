package com.ellifo.backend.controller;

import com.ellifo.backend.service.CurrentUserService;
import org.springframework.security.core.Authentication;

abstract class OrganizationScopedController {
  private final CurrentUserService currentUserService;

  OrganizationScopedController(CurrentUserService currentUserService) {
    this.currentUserService = currentUserService;
  }

  protected Integer organizationId(Authentication authentication) {
    return currentUserService.organizationId(authentication);
  }

  protected Integer academicYearId() {
    return currentUserService.academicYearId();
  }
}
