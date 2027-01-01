package com.ellifo.backend.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Wraps security as well as MVC so rejected requests are logged and MDC is always cleared. */
@Slf4j
@Component
@Order(-101)
public class RequestLoggingFilter extends OncePerRequestFilter {
  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    if (!"GET".equals(request.getMethod()) && !"HEAD".equals(request.getMethod())) return false;
    String path = request.getRequestURI().substring(request.getContextPath().length());
    return path.startsWith("/product/assets/")
        || path.startsWith("/product/page-assets/")
        || path.startsWith("/assets/")
        || path.startsWith("/favicon/")
        || path.equals("/favicon.ico");
  }

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
      FilterChain chain) throws ServletException, IOException {
    Map<String, String> previous = MDC.getCopyOfContextMap();
    long started = System.nanoTime();
    boolean failed = true;
    try {
      MDC.put("school", "unknown");
      MDC.put("schoolId", "-");
      MDC.put("user", "anonymous");
      MDC.put("userId", "-");
      MDC.put("method", safe(request.getMethod()));
      MDC.put("path", safe(request.getRequestURI()));
      chain.doFilter(request, response);
      failed = false;
    } finally {
      try {
        int status = failed ? 500 : response.getStatus();
        log.info("HTTP {} | {} {} | {} ms", status, MDC.get("method"), MDC.get("path"),
            (System.nanoTime() - started) / 1_000_000);
      } finally {
        if (previous == null) MDC.clear();
        else MDC.setContextMap(previous);
      }
    }
  }

  public static String safe(String value) {
    if (value == null || value.isBlank()) return "-";
    return value.replaceAll("[\\p{Cntrl}]", " ");
  }
}
