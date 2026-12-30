package com.ellifo.backend.controller.uicontroller;

import com.ellifo.backend.security.WebSessionService;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

/**
 * Controller handling user login, registration, web session creation, and logout operations.
 */
@Controller
@RequiredArgsConstructor
public class AuthWebController {

  private final WebsiteUiController websiteUiController;
  private final WebSessionService webSessionService;

  @GetMapping({ "/login", "/product/login" })
  public String loginPage(Authentication authentication, HttpServletRequest request, Model model) {
    return websiteUiController.login(request, authentication, model);
  }

  @GetMapping({ "/register", "/product/register" })
  public String registerPage(Authentication authentication, HttpServletRequest request, Model model) {
    return websiteUiController.register(request, authentication, model);
  }

  /**
   * Converts a token returned by the existing auth API into a server-side web session.
   */
  @PostMapping(value = { "/session", "/product/session" }, consumes = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  public SessionResponse createSession(
      @Valid @RequestBody SessionRequest sessionRequest,
      HttpServletRequest request,
      HttpServletResponse response) {
    webSessionService.establishSession(sessionRequest.token(), sessionRequest.rememberMe(), request, response);
    return new SessionResponse(true, "/dashboard");
  }

  @PostMapping({ "/logout", "/product/logout" })
  public String logout(HttpServletRequest request, HttpServletResponse response) {
    webSessionService.logout(request, response);
    return "redirect:/login";
  }

  public record SessionRequest(
      @NotBlank String token,
      @JsonProperty("remember_me") boolean rememberMe) {
  }

  public record SessionResponse(boolean success, String redirect) {
  }
}
