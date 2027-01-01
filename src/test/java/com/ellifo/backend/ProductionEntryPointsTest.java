package com.ellifo.backend;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.ellifo.backend.component.PdfComponent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
    "app.product.tenant-domain-suffix=ellifo.com",
    "app.google.client-id=configured-google-client",
    "app.google.redirect-uri=https://app.ellifo.com/auth.html"})
@ActiveProfiles("test")
@AutoConfigureMockMvc
class ProductionEntryPointsTest {
  @Autowired MockMvc mvc;
  @MockitoBean PdfComponent pdfComponent;

  @Test
  void productionPlatformRegistrationRendersWithoutRedirectingToMarketingWebsite() throws Exception {
    mvc.perform(get("/register").with(request -> { request.setServerName("app.ellifo.com"); return request; }))
        .andExpect(status().isOk())
        .andExpect(view().name("product/auth/register"))
        .andExpect(content().string(containsString("data-registration-step=\"0\"")))
        .andExpect(content().string(containsString("/favicon/favicon.ico")));
  }

  @Test
  void loginUsesConfiguredGoogleClientAndShowsSharedFavicon() throws Exception {
    mvc.perform(get("/login").with(request -> { request.setServerName("app.ellifo.com"); return request; }))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("content=\"configured-google-client\"")))
        .andExpect(content().string(containsString("content=\"https://app.ellifo.com/auth.html\"")))
        .andExpect(content().string(containsString("/favicon/favicon.ico")));
  }

  @Test
  void callbackAndFaviconsAreAvailableBeforeSigningIn() throws Exception {
    mvc.perform(get("/auth.html")).andExpect(status().isOk())
        .andExpect(content().string(containsString("/product/assets/auth/google-callback.js")));
    mvc.perform(get("/favicon/favicon.ico")).andExpect(status().isOk());
    mvc.perform(get("/favicon.ico")).andExpect(status().isOk());
    mvc.perform(get("/product/assets/auth/google-callback.js")).andExpect(status().isOk())
        .andExpect(content().string(containsString("ellifo-google-auth")));
  }
}
