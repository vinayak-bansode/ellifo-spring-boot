package com.ellifo.backend.controller.uicontroller;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.RequestMapping;

/** Shared error page for browser requests. Diagnostic details stay disabled outside local development. */
@Controller
public class ProductErrorController implements ErrorController {
  @Value("${app.errors.show-details:false}")
  private boolean showDetails;

  @RequestMapping("/error")
  public String error(HttpServletRequest request, Model model) {
    Object statusValue = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
    int status = statusValue instanceof Integer value ? value : 500;
    String path = (String) request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI);
    Throwable error = (Throwable) request.getAttribute(RequestDispatcher.ERROR_EXCEPTION);
    Throwable cause = rootCause(error);

    model.addAttribute("status", status);
    model.addAttribute("path", path == null || path.isBlank() ? request.getRequestURI() : path);
    model.addAttribute("title", titleFor(status));
    model.addAttribute("summary", summaryFor(status));
    model.addAttribute("showDetails", showDetails && cause != null);
    model.addAttribute("causeType", cause == null ? null : cause.getClass().getSimpleName());
    model.addAttribute("causeMessage", cause == null ? null : cause.getMessage());
    return "error";
  }

  private static Throwable rootCause(Throwable error) {
    if (error == null) return null;
    Throwable current = error;
    while (current.getCause() != null && current.getCause() != current) current = current.getCause();
    return current;
  }

  private static String titleFor(int status) {
    return switch (status) {
      case 400 -> "Request could not be completed";
      case 403 -> "Access is unavailable";
      case 404 -> "Page not found";
      case 405 -> "Action not supported";
      default -> "This page ran into a problem";
    };
  }

  private static String summaryFor(int status) {
    return switch (status) {
      case 400 -> "Some information in the request is missing or invalid.";
      case 403 -> "Your account does not have access to this page.";
      case 404 -> "The page may have moved or the address may be incorrect.";
      case 405 -> "This action is not available for this page.";
      default -> "The server could not finish rendering this page. The details below can help identify the cause.";
    };
  }
}
