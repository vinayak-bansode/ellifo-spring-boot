package com.ellifo.backend.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.filter.OncePerRequestFilter;

/** Exposes the existing API controller mappings under /api without moving MVC product pages. */
public class ApiPrefixFilter extends OncePerRequestFilter {
  public static final String API_PREFIX_REQUEST_ATTRIBUTE = "ellifo.apiPrefixRequest";

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    String uri = request.getRequestURI();
    String contextPath = request.getContextPath();
    String contextRelativePath = uri.substring(contextPath.length());
    if (!contextRelativePath.equals("/api") && !contextRelativePath.startsWith("/api/")) {
      filterChain.doFilter(request, response);
      return;
    }

    String mappedPath = contextRelativePath.substring("/api".length());
    if (mappedPath.isEmpty()) mappedPath = "/";
    request.setAttribute(API_PREFIX_REQUEST_ATTRIBUTE, Boolean.TRUE);
    String finalMappedPath = mappedPath;
    HttpServletRequest wrapped =
        new HttpServletRequestWrapper(request) {
          @Override
          public String getRequestURI() {
            return contextPath + finalMappedPath;
          }

          @Override
          public String getServletPath() {
            return finalMappedPath;
          }

          @Override
          public StringBuffer getRequestURL() {
            String original = super.getRequestURL().toString();
            int pathStart = original.indexOf(contextRelativePath);
            return pathStart < 0
                ? new StringBuffer(original)
                : new StringBuffer(
                    original.substring(0, pathStart)
                        + finalMappedPath
                        + original.substring(pathStart + contextRelativePath.length()));
          }
        };
    filterChain.doFilter(wrapped, response);
  }
}
