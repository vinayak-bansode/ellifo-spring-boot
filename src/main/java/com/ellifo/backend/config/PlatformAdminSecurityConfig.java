package com.ellifo.backend.config;

import com.ellifo.backend.security.PlatformAdminAccess;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Applies the same rule to every admin endpoint and panel asset, including future routes. */
@Configuration
@RequiredArgsConstructor
public class PlatformAdminSecurityConfig implements WebMvcConfigurer {
  private final PlatformAdminAccess access;

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(new HandlerInterceptor() {
      @Override
      public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        access.require(SecurityContextHolder.getContext().getAuthentication());
        return true;
      }
    }).addPathPatterns("/super-admin/**", "/api/super-admin/**").order(-100);
  }
}
