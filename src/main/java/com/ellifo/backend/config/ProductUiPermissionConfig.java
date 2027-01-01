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
        ProductUiAccess access = new ProductUiAccess(evaluator, authentication);
        String denial = access.pageDenial(path, request.getParameter("id") != null);
        if (denial != null) throw new AccessDeniedException(denial);
        return true;
      }
    });
  }
}
