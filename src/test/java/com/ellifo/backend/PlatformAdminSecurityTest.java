package com.ellifo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.ellifo.backend.component.PdfComponent;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "app.product.tenant-domain-suffix=ellifo.com")
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Transactional
class PlatformAdminSecurityTest {
  @Autowired MockMvc mvc;
  @Autowired UserRepository users;
  @Autowired OrganizationRepository organizations;
  @Autowired PasswordEncoder encoder;
  @Autowired ObjectMapper json;
  @MockitoBean PdfComponent pdfComponent;
  private Organization aps;
  private Organization other;
  private User admin;
  private String token;
  private MockHttpSession session;

  @BeforeEach
  void setup() throws Exception {
    aps = school("APS fixture", "aps");
    other = school("Other fixture", "other-school");
    admin = account("area.xperties@gmail.com", aps);
    login(admin);
  }

  private Organization school(String name, String slug) {
    var school = new Organization(); school.setName(name); school.setSlug(slug); school.setActive(true);
    return organizations.saveAndFlush(school);
  }

  private User account(String email, Organization school) {
    var user = new User(); user.setFirstName("Admin"); user.setLastName("Fixture"); user.setEmail(email);
    user.setPassword(encoder.encode("fixture-password")); user.setRole("ADMIN"); user.setUserType("SCHOOL");
    user.setActive(true); user.setOrganization(school);
    return users.saveAndFlush(user);
  }

  private MockHttpServletRequestBuilder aps(MockHttpServletRequestBuilder builder) {
    return builder.header("Host", "aps.ellifo.com").with(request -> {
      request.setServerName("aps.ellifo.com"); return request;
    });
  }

  private void login(User user) throws Exception {
    var body = json.createObjectNode().put("email", user.getEmail()).put("password", "fixture-password")
        .put("organization_id", user.getOrganization().getId());
    var login = mvc.perform(aps(post("/api/auth/login")).contentType(MediaType.APPLICATION_JSON)
        .content(body.toString())).andExpect(status().isOk()).andReturn();
    token = json.readTree(login.getResponse().getContentAsString()).get("token").asText();
    var response = mvc.perform(aps(post("/session")).contentType(MediaType.APPLICATION_JSON)
        .content(json.createObjectNode().put("token", token).toString()))
        .andExpect(status().isOk()).andReturn();
    session = (MockHttpSession) response.getRequest().getSession(false);
  }

  @Test
  void normalApsLoginOpensOwnPanelAndReadsAdminApisWithoutAnotherOtp() throws Exception {
    mvc.perform(aps(get("/super-admin/panel")).session(session)).andExpect(status().isOk())
        .andExpect(view().name("super-admin/index"))
        .andExpect(content().string(containsString("data-admin-email=\"area.xperties@gmail.com\"")))
        .andExpect(content().string(not(containsString("login-step-otp"))))
        .andExpect(content().string(containsString("name=\"_csrf\"")));
    mvc.perform(aps(get("/super-admin/stats")).session(session)).andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
    mvc.perform(aps(get("/api/super-admin/stats")).header("Authorization", "Bearer " + token))
        .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
    mvc.perform(aps(get("/super-admin/panel/panel.js")).session(session)).andExpect(status().isOk());
  }

  @Test
  void secondNamedApsAccountAlsoUsesNormalAuthentication() throws Exception {
    login(account("vinayakbansode5@gmail.com", aps));
    mvc.perform(aps(get("/super-admin/panel")).session(session)).andExpect(status().isOk());
  }

  @Test
  void allowsNoOtherHostOrAccountEvenWithAValidSchoolLogin() throws Exception {
    mvc.perform(get("/super-admin/panel").session(session).header("Host", "app.ellifo.com")
        .with(request -> { request.setServerName("app.ellifo.com"); return request; }))
        .andExpect(status().isForbidden());
    login(account("other@example.com", aps));
    mvc.perform(aps(get("/super-admin/panel")).session(session)).andExpect(status().isForbidden());
    mvc.perform(aps(get("/super-admin/stats")).session(session)).andExpect(status().isForbidden());
  }

  @Test
  void listedEmailFromAnotherSchoolCannotAdministerThePlatform() throws Exception {
    login(account("area.xperties@gmail.com", other));
    mvc.perform(aps(get("/super-admin/panel")).session(session)).andExpect(status().isForbidden());
    mvc.perform(aps(get("/api/super-admin/stats")).header("Authorization", "Bearer " + token))
        .andExpect(status().isForbidden());
  }

  @Test
  void anonymousRequestsStillRequireNormalLoginAndOldOtpRoutesDoNotIssueAccess() throws Exception {
    mvc.perform(aps(get("/super-admin/panel")).accept(MediaType.TEXT_HTML)).andExpect(status().isFound())
        .andExpect(redirectedUrl("/login"));
    mvc.perform(aps(get("/api/super-admin/stats"))).andExpect(status().isUnauthorized());
    mvc.perform(aps(post("/super-admin/login/request-otp")).contentType(MediaType.APPLICATION_JSON)
        .content("{\"email\":\"area.xperties@gmail.com\"}"))
        .andExpect(status().is4xxClientError());
  }

  @Test
  void cookieBasedAdminChangesRequireTheCsrfTokenFromTheActualPanel() throws Exception {
    String path = "/super-admin/organizations/" + other.getId() + "/toggle-status";
    mvc.perform(aps(patch(path)).session(session)).andExpect(status().isForbidden());
    MvcResult panel = mvc.perform(aps(get("/super-admin/panel")).session(session))
        .andExpect(status().isOk()).andReturn();
    var matcher = Pattern.compile("name=\"_csrf\"[^>]*content=\"([^\"]+)\"")
        .matcher(panel.getResponse().getContentAsString());
    assertThat(matcher.find()).isTrue();
    mvc.perform(aps(patch(path)).session(session).header("X-CSRF-TOKEN", matcher.group(1))
        .header("Origin", "https://aps.ellifo.com")).andExpect(status().isOk());
    assertThat(organizations.findById(other.getId()).orElseThrow().isActive()).isFalse();
  }

  @Test
  void revokedMembershipIsCheckedImmediatelyAndNoEcRoutesAreIntroduced() throws Exception {
    admin.setActive(false); users.saveAndFlush(admin);
    mvc.perform(aps(get("/super-admin/panel")).session(session)).andExpect(status().isForbidden());
    admin.setActive(true); users.saveAndFlush(admin);
    mvc.perform(aps(get("/ec/adminpanel")).session(session)).andExpect(status().isNotFound());
    mvc.perform(aps(get("/educloudadmin/ec/adminpanel")).session(session)).andExpect(status().isNotFound());
  }
}
