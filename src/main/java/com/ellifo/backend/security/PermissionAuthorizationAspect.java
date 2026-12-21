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
@Order(Ordered.LOWEST_PRECEDENCE - 10)
@RequiredArgsConstructor
public class PermissionAuthorizationAspect {
    private final PermissionEvaluator permissionEvaluator;

    @Around("@annotation(requiresPermission)")
    public Object enforceMethodPermission(ProceedingJoinPoint invocation,
            RequiresPermission requiresPermission) throws Throwable {
        permissionEvaluator.require(SecurityContextHolder.getContext().getAuthentication(),
                requiresPermission.value(), requiresPermission.allowScoped());
        return invocation.proceed();
    }

    @Around("@annotation(requiresAnyPermission)")
    public Object enforceMethodAnyPermission(ProceedingJoinPoint invocation,
            RequiresAnyPermission requiresAnyPermission) throws Throwable {
        permissionEvaluator.requireAny(SecurityContextHolder.getContext().getAuthentication(),
                requiresAnyPermission.allowScoped(), requiresAnyPermission.value());
        return invocation.proceed();
    }

    @Around("@annotation(requiresAllPermissions)")
    public Object enforceMethodAllPermissions(ProceedingJoinPoint invocation,
            RequiresAllPermissions requiresAllPermissions) throws Throwable {
        permissionEvaluator.requireAll(SecurityContextHolder.getContext().getAuthentication(),
                requiresAllPermissions.value());
        return invocation.proceed();
    }

    @Around("@within(requiresPermission) && !@annotation(com.ellifo.backend.security.RequiresPermission)")
    public Object enforceClassPermission(ProceedingJoinPoint invocation,
            RequiresPermission requiresPermission) throws Throwable {
        permissionEvaluator.require(SecurityContextHolder.getContext().getAuthentication(),
                requiresPermission.value(), requiresPermission.allowScoped());
        return invocation.proceed();
    }

    @Around("@within(requiresAnyPermission) && !@annotation(com.ellifo.backend.security.RequiresAnyPermission)")
    public Object enforceClassAnyPermission(ProceedingJoinPoint invocation,
            RequiresAnyPermission requiresAnyPermission) throws Throwable {
        permissionEvaluator.requireAny(SecurityContextHolder.getContext().getAuthentication(),
                requiresAnyPermission.allowScoped(), requiresAnyPermission.value());
        return invocation.proceed();
    }

    @Around("@within(requiresAllPermissions) && !@annotation(com.ellifo.backend.security.RequiresAllPermissions)")
    public Object enforceClassAllPermissions(ProceedingJoinPoint invocation,
            RequiresAllPermissions requiresAllPermissions) throws Throwable {
        permissionEvaluator.requireAll(SecurityContextHolder.getContext().getAuthentication(),
                requiresAllPermissions.value());
        return invocation.proceed();
    }

    @Around("@annotation(requiresRole)")
    public Object enforceMethodRole(ProceedingJoinPoint invocation, RequiresRole requiresRole) throws Throwable {
        permissionEvaluator.requireRole(SecurityContextHolder.getContext().getAuthentication(), requiresRole.value());
        return invocation.proceed();
    }

    @Around("@within(requiresRole) && !@annotation(com.ellifo.backend.security.RequiresRole)")
    public Object enforceClassRole(ProceedingJoinPoint invocation, RequiresRole requiresRole) throws Throwable {
        permissionEvaluator.requireRole(SecurityContextHolder.getContext().getAuthentication(), requiresRole.value());
        return invocation.proceed();
    }
}
