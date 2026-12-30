package com.ellifo.backend.config;

import com.ellifo.backend.security.PermissionEvaluator;
import com.ellifo.backend.security.ProductUiAccess;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Also enforce navigation grants when a product URL is entered directly. */
@Configuration
@RequiredArgsConstructor
public class ProductUiPermissionConfig implements WebMvcConfigurer {
  private final PermissionEvaluator evaluator;

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(new HandlerInterceptor() {
      @Override
      public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod method)
            || !method.getBeanType().getPackageName().equals("com.ellifo.backend.controller.uicontroller")) return true;
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken)) return true;
        String path = request.getRequestURI().substring(request.getContextPath().length());
        String entity = ProductUiAccess.entity(path);
        if (entity == null && !path.equals("/access-control")) return true;
        ProductUiAccess access = new ProductUiAccess(evaluator, authentication);
        if (!access.route(path)) throw new AccessDeniedException("You do not have access to this page.");
        if (entity != null && (path.endsWith("/new") || path.endsWith("/form") || path.endsWith("/edit"))) {
          String action = path.endsWith("/edit") || request.getParameter("id") != null ? "EDIT" : "ADD";
          if (!access.allows(action + "_" + entity)) throw new AccessDeniedException("You do not have permission to change these records.");
        }
        return true;
      }
    });
  }
}
