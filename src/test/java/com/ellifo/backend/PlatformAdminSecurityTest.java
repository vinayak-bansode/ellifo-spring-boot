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
  @Autowired com.ellifo.backend.repository.OtpRepository otps;
  @Autowired com.ellifo.backend.repository.ContactEnquiryRepository contactEnquiries;
  @Autowired com.ellifo.backend.repository.MessageTemplateRepository messageTemplates;
  @Autowired com.ellifo.backend.repository.PlatformAdminMessageRepository sentMessages;
  @MockitoBean PdfComponent pdfComponent;
  @MockitoBean org.springframework.mail.javamail.JavaMailSender mail;
  private Organization aps;
  private Organization other;
  private User admin;
  private String token;
  private MockHttpSession session;

  @BeforeEach
  void setup() throws Exception {
    org.mockito.Mockito.when(mail.createMimeMessage()).thenAnswer(invocation ->
        new jakarta.mail.internet.MimeMessage((jakarta.mail.Session) null));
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
  void panelDataRoutesReturnTheirExpectedContracts() throws Exception {
    var otp = new com.ellifo.backend.entity.Otp();
    otp.setEmail("panel-fixture@example.com"); otp.setCode("123456");
    otp.setExpiresAt(java.time.Instant.now().plusSeconds(300));
    otps.saveAndFlush(otp);
    mvc.perform(aps(get("/super-admin/otps")).session(session)
        .param("search", "panel-fixture").param("status", "VALID"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].code").value("123456"))
        .andExpect(jsonPath("$.data[0].is_used").value(false));
    mvc.perform(aps(get("/super-admin/db/tables")).session(session))
        .andExpect(status().isOk()).andExpect(jsonPath("$.data").isArray())
        .andExpect(jsonPath("$.data[?(@.name == 'ORGANIZATIONS')]").isNotEmpty());
    mvc.perform(aps(get("/super-admin/logs/files")).session(session))
        .andExpect(status().isOk()).andExpect(jsonPath("$.data").isArray());
    mvc.perform(aps(get("/super-admin/message-templates")).session(session).param("channel", "EMAIL"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.data").isArray())
        .andExpect(jsonPath("$.emailFrom").value("test@example.com"));
    mvc.perform(aps(get("/api/super-admin/message-templates"))
        .header("Authorization", "Bearer " + token).param("channel", "EMAIL"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
    mvc.perform(aps(get("/super-admin/messages")).session(session).param("limit", "200"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.data").isArray())
        .andExpect(jsonPath("$.count").value(0));
    mvc.perform(aps(get("/super-admin/templates/options")).session(session))
        .andExpect(status().isOk()).andExpect(jsonPath("$.data.types").isArray())
        .andExpect(jsonPath("$.data.organizations").isArray()).andExpect(jsonPath("$.data.files").isMap());
  }

  @Test
  void newPanelDataRoutesRequirePlatformAdminAccess() throws Exception {
    login(account("ordinary@example.com", aps));
    for (String path : java.util.List.of("/super-admin/otps", "/super-admin/db/tables",
        "/super-admin/logs/files", "/super-admin/logs/download?file=ellifo-spring.log",
        "/super-admin/message-templates", "/super-admin/messages",
        "/super-admin/contact-enquiries/1/messages")) {
      mvc.perform(aps(get(path)).session(session)).andExpect(status().isForbidden());
      mvc.perform(aps(get("/api" + path)).header("Authorization", "Bearer " + token))
          .andExpect(status().isForbidden());
    }
  }

  @Test
  void messageTemplateRoutesSupportThePanelCrudAndKeepPlatformScope() throws Exception {
    var created = mvc.perform(aps(post("/api/super-admin/message-templates"))
        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
        .content("""
            {"channel":"EMAIL","name":"Panel fixture","subject":"Welcome","body":"Hello","is_active":true}
            """))
        .andExpect(status().isOk()).andExpect(jsonPath("$.data.organization_id").value(-1))
        .andReturn();
    int id = json.readTree(created.getResponse().getContentAsString()).path("data").path("id").asInt();
    mvc.perform(aps(put("/api/super-admin/message-templates/" + id))
        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
        .content("{\"body\":\"Updated\",\"is_active\":false}"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.data.body").value("Updated"))
        .andExpect(jsonPath("$.data.is_active").value(false));
    mvc.perform(aps(delete("/api/super-admin/message-templates/" + id))
        .header("Authorization", "Bearer " + token)).andExpect(status().isOk());
  }

  @Test
  void platformTemplatesUseExistingGlobalRowsAndSchoolTemplatesStaySeparate() throws Exception {
    var global = new com.ellifo.backend.entity.MessageTemplate();
    global.setOrganizationId(-1); global.setName("Global fixture");
    global.setChannel(com.ellifo.backend.constants.MessageChannel.EMAIL);
    global.setSubject("Global subject"); global.setBody("Global body");
    global.setCreatedAt(java.time.Instant.now()); global.setUpdatedAt(java.time.Instant.now());
    messageTemplates.saveAndFlush(global);
    var schoolTemplate = new com.ellifo.backend.entity.MessageTemplate();
    schoolTemplate.setOrganizationId(aps.getId()); schoolTemplate.setName("School fixture");
    schoolTemplate.setChannel(com.ellifo.backend.constants.MessageChannel.EMAIL);
    schoolTemplate.setSubject("School subject"); schoolTemplate.setBody("School body");
    schoolTemplate.setCreatedAt(java.time.Instant.now()); schoolTemplate.setUpdatedAt(java.time.Instant.now());
    messageTemplates.saveAndFlush(schoolTemplate);
    mvc.perform(aps(get("/super-admin/message-templates")).session(session).param("channel", "EMAIL"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(1))
        .andExpect(jsonPath("$.data[0].id").value(global.getId()));
    mvc.perform(aps(get("/api/message-templates")).header("Authorization", "Bearer " + token))
        .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(1))
        .andExpect(jsonPath("$.data[0].id").value(schoolTemplate.getId()));
    mvc.perform(aps(put("/api/super-admin/message-templates/" + schoolTemplate.getId()))
        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
        .content("{\"body\":\"Wrong scope\"}"))
        .andExpect(status().is4xxClientError());
    mvc.perform(aps(post("/api/super-admin/messages/email"))
        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
        .content(json.createObjectNode().put("to", "fixture@example.com").put("subject", "Global subject")
            .put("body", "Global body").put("templateId", global.getId()).toString()))
        .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].template_id").value(global.getId()));
  }

  @Test
  void historicalMessagesWithDeletedReferencesRemainVisible() throws Exception {
    var historical = new com.ellifo.backend.entity.PlatformAdminMessage();
    historical.setChannel(com.ellifo.backend.constants.MessageChannel.EMAIL);
    historical.setStatus(com.ellifo.backend.constants.SentMessageStatus.SENT);
    historical.setRecipient("historical@example.com"); historical.setBody("Legacy message");
    historical.setEnquiryId(Integer.MAX_VALUE); historical.setTemplateId(Integer.MAX_VALUE);
    historical.setTemplateName("Deleted template");
    sentMessages.saveAndFlush(historical);
    mvc.perform(aps(get("/super-admin/messages")).session(session))
        .andExpect(status().isOk()).andExpect(jsonPath("$.count").value(1))
        .andExpect(jsonPath("$.data[0].recipient").value("historical@example.com"))
        .andExpect(jsonPath("$.data[0].template_name").value("Deleted template"))
        .andExpect(jsonPath("$.data[0].enquiry_id").value(Integer.MAX_VALUE))
        .andExpect(jsonPath("$.data[0].enquiry").isEmpty());
  }

  @Test
  void panelMessagesPersistAndHistorySupportsFiltersLimitsAndEnquiryLinks() throws Exception {
    var enquiry = new com.ellifo.backend.entity.ContactEnquiry();
    enquiry.setName("Message history fixture");
    contactEnquiries.saveAndFlush(enquiry);
    mvc.perform(aps(post("/api/super-admin/messages/email"))
        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
        .content(json.createObjectNode().put("to", "recipient@example.com").put("subject", "Fixture subject")
            .put("body", "Fixture email body").put("enquiryId", enquiry.getId()).toString()))
        .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data[0].status").value("SENT"))
        .andExpect(jsonPath("$.data[0].sent_by").value(admin.getEmail()));
    mvc.perform(aps(post("/api/super-admin/messages/whatsapp"))
        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
        .content("{\"to\":\"9876543210, invalid-number\",\"body\":\"Fixture & message\"}"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.links[0].url").value("https://wa.me/919876543210?text=Fixture+%26+message"))
        .andExpect(jsonPath("$.data[0].status").value("OPENED"))
        .andExpect(jsonPath("$.data[1].status").value("INVALID"));
    mvc.perform(aps(get("/super-admin/messages")).session(session).param("limit", "1"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.count").value(3))
        .andExpect(jsonPath("$.data.length()").value(1))
        .andExpect(jsonPath("$.data[0].recipient").value("invalid-number"));
    mvc.perform(aps(get("/super-admin/messages")).session(session)
        .param("channel", "email").param("status", "sent").param("search", "fixture subject"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.count").value(1))
        .andExpect(jsonPath("$.data[0].enquiry.id").value(enquiry.getId()));
    mvc.perform(aps(get("/super-admin/contact-enquiries/" + enquiry.getId() + "/messages")).session(session))
        .andExpect(status().isOk()).andExpect(jsonPath("$.count").value(1));
    mvc.perform(aps(get("/super-admin/contact-enquiries")).session(session).param("search", "Message history fixture"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].followups.email").value(1))
        .andExpect(jsonPath("$.data[0].followups.whatsapp").value(0));
    org.mockito.Mockito.verify(mail).send(org.mockito.ArgumentMatchers.any(jakarta.mail.internet.MimeMessage.class));
  }

  @Test
  void failedEmailsAreRecordedAndSendingRequiresValidInputAndCsrf() throws Exception {
    org.mockito.Mockito.doThrow(new org.springframework.mail.MailSendException("SMTP fixture failure"))
        .when(mail).send(org.mockito.ArgumentMatchers.any(jakarta.mail.internet.MimeMessage.class));
    mvc.perform(aps(post("/api/super-admin/messages/email"))
        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
        .content("{\"to\":\"recipient@example.com\",\"subject\":\"Fixture\",\"body\":\"Hello\"}"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.data[0].status").value("FAILED"));
    mvc.perform(aps(get("/super-admin/messages")).session(session).param("status", "FAILED"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.count").value(1));
    mvc.perform(aps(post("/super-admin/messages/email")).session(session)
        .contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isForbidden());
    mvc.perform(aps(post("/api/super-admin/messages/email"))
        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isBadRequest());
    mvc.perform(aps(get("/super-admin/messages")).session(session).param("status", "UNKNOWN"))
        .andExpect(status().isBadRequest());
    mvc.perform(aps(get("/super-admin/messages")).session(session).param("limit", "0"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(1));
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
