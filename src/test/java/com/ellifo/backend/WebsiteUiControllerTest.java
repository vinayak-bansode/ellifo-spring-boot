package com.ellifo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ellifo.backend.controller.uicontroller.TenantHostResolver;
import com.ellifo.backend.controller.uicontroller.WebsiteUiController;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.repository.OrganizationRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.ui.ConcurrentModel;

class WebsiteUiControllerTest {
  private final OrganizationRepository organizations = mock(OrganizationRepository.class);
  private final WebsiteUiController controller =
      new WebsiteUiController(new TenantHostResolver("localhost"), organizations);

  @org.junit.jupiter.api.BeforeEach
  void configurePlatformHost() {
    org.springframework.test.util.ReflectionTestUtils.setField(controller, "platformHostLabel", "app");
  }

  @Test
  void genericLoginProvidesNamedSchoolChoices() {
    var schools = java.util.List.of(new com.ellifo.backend.dto.SchoolLoginOptionDto(7, "Model School", "model-school"));
    Organization school = new Organization(); school.setId(7); school.setName("Model School"); school.setActive(true); school.setSlug("model-school");
    when(organizations.findAll(org.mockito.ArgumentMatchers.any(org.springframework.data.domain.Sort.class)))
        .thenReturn(java.util.List.of(school));
    var request = new MockHttpServletRequest(); request.setServerName("localhost");
    var model = new ConcurrentModel();
    assertThat(controller.login(request, null, model)).isEqualTo("product/auth/login");
    assertThat(model).containsEntry("loginSchools", schools).doesNotContainKey("tenantOrganizationId");
  }

  @Test
  void platformHostLoginAlsoProvidesSchoolChoices() {
    var schools = java.util.List.of(new com.ellifo.backend.dto.SchoolLoginOptionDto(7, "Model School", "model-school"));
    Organization school = new Organization(); school.setId(7); school.setName("Model School"); school.setActive(true); school.setSlug("model-school");
    when(organizations.findAll(org.mockito.ArgumentMatchers.any(org.springframework.data.domain.Sort.class)))
        .thenReturn(java.util.List.of(school));
    var request = new MockHttpServletRequest(); request.setServerName("app.localhost");
    var model = new ConcurrentModel();
    assertThat(controller.login(request, null, model)).isEqualTo("product/auth/login");
    assertThat(model).containsEntry("loginSchools", schools)
        .containsEntry("tenantDomainSuffix", "localhost");
  }

  @Test
  void platformHostRegistrationOpensTheSchoolRegistrationForm() {
    var request = new MockHttpServletRequest();
    request.setServerName("app.localhost");
    request.setRequestURI("/register");
    var model = new ConcurrentModel();
    assertThat(controller.register(request, null, model)).isEqualTo("product/auth/register");
    org.mockito.Mockito.verify(organizations, org.mockito.Mockito.never())
        .findBySlugIgnoreCaseAndActiveTrueAndDeletedAtIsNull("app");
  }

  @Test
  void validTenantRootShowsThatOrganizationsLoginPage() {
    Organization school = new Organization();
    school.setId(28);
    school.setName("APS School");
    when(organizations.findBySlugIgnoreCaseAndActiveTrueAndDeletedAtIsNull("aps"))
        .thenReturn(Optional.of(school));
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setServerName("aps.localhost");
    ConcurrentModel model = new ConcurrentModel();

    assertThat(controller.home(request, null, model)).isEqualTo("product/auth/login");
    assertThat(model).containsEntry("tenantOrganizationId", 28)
        .containsEntry("tenantOrganizationName", "APS School");
  }

  @Test
  void unknownTenantRootFallsBackToThePublicWebsite() {
    when(organizations.findBySlugIgnoreCaseAndActiveTrueAndDeletedAtIsNull("missing-school"))
        .thenReturn(Optional.empty());
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setServerName("missing-school.localhost");

    assertThat(controller.home(request, null, new ConcurrentModel())).isEqualTo("redirect:https://ellifo.com");
  }

  @Test
  void validTenantLoginUsesSchoolContextAndTenantRegistrationReturnsToLogin() {
    Organization school = new Organization();
    school.setId(27);
    school.setName("Example School");
    school.setLogoUrl("/uploads/example-school-logo.png");
    when(organizations.findBySlugIgnoreCaseAndActiveTrueAndDeletedAtIsNull("example-school"))
        .thenReturn(Optional.of(school));
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setServerName("example-school.localhost");
    ConcurrentModel model = new ConcurrentModel();

    assertThat(controller.login(request, null, model)).isEqualTo("product/auth/login");
    assertThat(model).containsEntry("tenantOrganizationId", 27)
        .containsEntry("tenantOrganizationName", "Example School")
        .containsEntry("tenantOrganizationLogoUrl", "/uploads/example-school-logo.png");
    assertThat(controller.register(request, null, new ConcurrentModel())).isEqualTo("redirect:/login");
  }

  @Test
  void unknownTenantDoesNotOpenRegistration() {
    when(organizations.findBySlugIgnoreCaseAndActiveTrueAndDeletedAtIsNull("missing-school"))
        .thenReturn(Optional.empty());
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setServerName("missing-school.localhost");

    assertThat(controller.register(request, null, new ConcurrentModel())).isEqualTo("redirect:https://ellifo.com");
  }
}
