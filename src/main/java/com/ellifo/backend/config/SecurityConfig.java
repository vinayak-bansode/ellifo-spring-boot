package com.ellifo.backend.config;

import com.ellifo.backend.security.MustChangePasswordFilter;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.core.annotation.Order;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
public class SecurityConfig {

  /**
   * Order 1: Header-based detection for Mobile App (Flutter) and REST API clients.
   * Mobile API requests use bearer tokens. Browser API calls without an Authorization header
   * are handled by the session chain below.
   */
  @Bean
  @Order(1)
  SecurityFilterChain jwtSecurityFilterChain(
      HttpSecurity http, MustChangePasswordFilter mustChangePasswordFilter,
      com.ellifo.backend.repository.OrganizationRepository organizations) throws Exception {
    return http.securityMatcher(
            new OrRequestMatcher(
                request -> request.getHeader("Authorization") != null,
                request -> request.getRequestURI() != null && request.getRequestURI().contains("/api/"),
                new AntPathRequestMatcher("/auth/**"),
                new AntPathRequestMatcher("/api/**")
            ))
        .cors(Customizer.withDefaults())
        .csrf(csrf -> csrf.disable()) // Stateless JWT API uses Bearer tokens.
        .formLogin(form -> form.disable())
        .httpBasic(basic -> basic.disable())
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(
            auth ->
                auth.dispatcherTypeMatchers(DispatcherType.ERROR)
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/auth/health")
                    .permitAll()
                    .requestMatchers(
                        HttpMethod.POST,
                        "/auth/login",
                        "/auth/signinwithgoogle",
                        "/auth/refresh-token",
                        "/auth/send-otp",
                        "/auth/verify-otp",
                        "/auth/reset-password",
                        "/auth/register")
                    .permitAll()
                    .requestMatchers("/public/**", "/api/public/**")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/", "/**/*.html", "/assets/**", "/favicon/**", "/favicon.ico", "/robots.txt", "/sitemap.xml", "/llms.txt", "/templates/download/**", "/uploads/fee-receipts/**")
                    .permitAll()
                    .anyRequest()
                    .authenticated())
        .oauth2ResourceServer(oauth -> oauth
            .jwt(Customizer.withDefaults())
            .authenticationEntryPoint((request, response, authException) -> writeUnauthorized(response, true)))
        .exceptionHandling(
            exceptions -> exceptions.authenticationEntryPoint(
                (request, response, authException) -> writeUnauthorized(response, true)))
        .addFilterAfter(new com.ellifo.backend.security.RequestIdentityFilter(organizations),
            BearerTokenAuthenticationFilter.class)
        .addFilterAfter(mustChangePasswordFilter, com.ellifo.backend.security.RequestIdentityFilter.class)
        .build();
  }

  /**
   * Order 2: Web Application Browser Sessions.
   * Matches all non-JWT requests automatically using JSESSIONID cookies.
   */
  @Bean
  @Order(2)
  SecurityFilterChain productUiSecurityFilterChain(
      HttpSecurity http,
      com.ellifo.backend.repository.OrganizationRepository organizations,
      org.springframework.security.web.context.SecurityContextRepository productSecurityContextRepository)
      throws Exception {
    return http
        .cors(Customizer.withDefaults())
        .csrf(csrf -> csrf.requireCsrfProtectionMatcher(request ->
            !java.util.Set.of("GET", "HEAD", "OPTIONS", "TRACE").contains(request.getMethod())
                && request.getRequestURI().substring(request.getContextPath().length()).startsWith("/super-admin/")))
        .securityContext(
            context ->
                context.securityContextRepository(productSecurityContextRepository)
                    .requireExplicitSave(true))
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
        .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
        .authorizeHttpRequests(
            auth ->
                auth.dispatcherTypeMatchers(DispatcherType.ERROR)
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/", "/login", "/register", "/product/login", "/product/register")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/**/*.html", "/assets/**", "/favicon/**", "/favicon.ico", "/robots.txt", "/sitemap.xml", "/llms.txt")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/product/assets/**", "/product/page-assets/**")
                    .permitAll()
                    .requestMatchers("/product/login", "/product/register")
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, "/session", "/logout", "/product/session", "/product/logout")
                    .permitAll()
                    .requestMatchers("/public/**")
                    .permitAll()
                    .anyRequest()
                    .authenticated())
        .addFilterAfter(new com.ellifo.backend.security.RequestIdentityFilter(organizations),
            org.springframework.security.web.context.SecurityContextHolderFilter.class)
        .formLogin(form -> form.disable())
        .httpBasic(basic -> basic.disable())
        .exceptionHandling(exceptions -> exceptions
            .authenticationEntryPoint((request, response, authException) -> {
              String accept = request.getHeader("Accept");
              boolean browserPageRequest = HttpMethod.GET.matches(request.getMethod())
                  && accept != null
                  && accept.toLowerCase(java.util.Locale.ROOT).contains(MediaType.TEXT_HTML_VALUE);
              if (browserPageRequest) {
                response.sendRedirect(request.getContextPath() + "/login");
              } else {
                writeUnauthorized(response, false);
              }
            }))
        .build();
  }

  @Bean
  org.springframework.security.web.context.SecurityContextRepository
  productSecurityContextRepository() {
    return new org.springframework.security.web.context.HttpSessionSecurityContextRepository();
  }

  @Bean
  CorsConfigurationSource corsConfigurationSource() {
    CorsConfiguration configuration = new CorsConfiguration();
    configuration.setAllowedOriginPatterns(
        List.of(
            "http://localhost",
            "http://localhost:*",
            "https://localhost",
            "https://localhost:*",
            "http://127.0.0.1",
            "http://127.0.0.1:*",
            "https://127.0.0.1",
            "https://127.0.0.1:*",
            "http://*.localhost",
            "http://*.localhost:*",
            "https://*.localhost",
            "https://*.localhost:*",
            "https://ellifo.com",
            "https://*.ellifo.com"));
    configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
    configuration.setAllowedHeaders(
        List.of(
            "Authorization",
            "Content-Type",
            "Accept",
            "Accept-Language",
            "X-Academic-Year-Id",
            "X-Client-Platform"));
    configuration.setExposedHeaders(
        List.of("Authorization", "X-Enabled-Features", "X-Current-Academic-Year-Id"));

    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", configuration);
    return source;
  }

  @Bean
  org.springframework.boot.web.servlet.FilterRegistrationBean<ApiPrefixFilter> apiPrefixFilter() {
    org.springframework.boot.web.servlet.FilterRegistrationBean<ApiPrefixFilter> registration =
        new org.springframework.boot.web.servlet.FilterRegistrationBean<>();
    registration.setFilter(new ApiPrefixFilter());
    registration.setName("apiPrefixFilter");
    registration.addUrlPatterns("/*");
    registration.setOrder(org.springframework.core.Ordered.HIGHEST_PRECEDENCE);
    return registration;
  }

  @Bean
  PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  SecretKey jwtSecretKey(@Value("${app.jwt.secret}") String secret) {
    byte[] key = secret.getBytes(StandardCharsets.UTF_8);
    if (key.length < 32) {
      throw new IllegalArgumentException("JWT_SECRET must contain at least 32 bytes");
    }
    return new SecretKeySpec(key, "HmacSHA256");
  }

  @Bean
  JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
    return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSecretKey));
  }

  @Bean
  JwtDecoder jwtDecoder(
      SecretKey jwtSecretKey,
      @Value("${app.jwt.issuer}") String issuer,
      @Value("${app.jwt.audience}") String audience) {
    NimbusJwtDecoder decoder =
        NimbusJwtDecoder.withSecretKey(jwtSecretKey).macAlgorithm(MacAlgorithm.HS256).build();
    decoder.setJwtValidator(
        new DelegatingOAuth2TokenValidator<>(
            JwtValidators.createDefaultWithIssuer(issuer),
            new JwtClaimValidator<List<String>>(
                "aud", values -> values != null && values.contains(audience)),
            new JwtClaimValidator<Instant>(
                "exp", value -> value != null && value.isAfter(Instant.now())),
            new JwtClaimValidator<String>("sub", SecurityConfig::isValidUserId)));
    return decoder;
  }

  private static boolean isValidUserId(String subject) {
    try {
      return subject != null && Integer.parseInt(subject) > 0;
    } catch (NumberFormatException exception) {
      return false;
    }
  }

  private static void writeUnauthorized(HttpServletResponse response, boolean bearer) throws IOException {
    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    if (bearer) response.setHeader("WWW-Authenticate", "Bearer");
    response.getWriter().write(
        "{\"success\":false,\"message\":\"Authentication required\",\"data\":null}");
  }
}
