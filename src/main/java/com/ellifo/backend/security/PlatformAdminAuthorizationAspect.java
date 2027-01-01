package com.ellifo.backend.security;

import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
@RequiredArgsConstructor
public class PlatformAdminAuthorizationAspect {
  private final PlatformAdminAccess access;

  @Around("@within(com.ellifo.backend.security.RequiresPlatformAdmin) || @annotation(com.ellifo.backend.security.RequiresPlatformAdmin)")
  public Object authorize(ProceedingJoinPoint invocation) throws Throwable {
    access.require(SecurityContextHolder.getContext().getAuthentication());
    return invocation.proceed();
  }
}
