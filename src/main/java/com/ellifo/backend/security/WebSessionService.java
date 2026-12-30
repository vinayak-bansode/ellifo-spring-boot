package com.ellifo.backend.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;

/**
 * Manages server-side HTTP web sessions created from OAuth2/JWT authentication tokens.
 */
@Service
@RequiredArgsConstructor
public class WebSessionService {

    private final JwtDecoder jwtDecoder;
    private final SecurityContextRepository productSecurityContextRepository;

    /**
     * Establishes a server-side session using the provided JWT access token.
     */
    public void establishSession(
            String accessToken,
            boolean rememberMe,
            HttpServletRequest request,
            HttpServletResponse response) {
        Jwt jwt = jwtDecoder.decode(accessToken);
        JwtAuthenticationToken authentication = new JwtAuthenticationToken(jwt, List.of(), jwt.getSubject());

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);

        HttpSession session = request.getSession(true);
        session.setAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                context);

        if (rememberMe) {
            session.setMaxInactiveInterval(60 * 60 * 24 * 30);
            response.addHeader(
                    "Set-Cookie",
                    ResponseCookie.from("JSESSIONID", session.getId())
                            .httpOnly(true)
                            .secure(request.isSecure())
                            .sameSite("Lax")
                            .path("/")
                            .maxAge(Duration.ofDays(30))
                            .build()
                            .toString());
        }

        productSecurityContextRepository.saveContext(context, request, response);
    }

    /**
     * Clears the security context and invalidates the current HTTP session.
     */
    public void logout(HttpServletRequest request, HttpServletResponse response) {
        SecurityContextHolder.clearContext();
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        productSecurityContextRepository.saveContext(
                SecurityContextHolder.createEmptyContext(),
                request,
                response);
    }
}
