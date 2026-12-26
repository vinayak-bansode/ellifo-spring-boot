package com.ellifo.backend.config;

import com.ellifo.backend.security.MustChangePasswordFilter;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import jakarta.servlet.DispatcherType;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
public class SecurityConfig {
  @Bean
  SecurityFilterChain securityFilterChain(
      HttpSecurity http, MustChangePasswordFilter mustChangePasswordFilter) throws Exception {
    return http.cors(Customizer.withDefaults())
        .csrf(csrf -> csrf.disable()) // This API uses only Authorization: Bearer tokens.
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
                    .requestMatchers(HttpMethod.GET, "/templates/download/**")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/uploads/fee-receipts/**")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/public/locations/**")
                    .permitAll()
                    .requestMatchers("/public/**")
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, "/auth/login")
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, "/auth/register")
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, "/auth/signinwithgoogle")
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, "/auth/refresh-token")
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, "/auth/send-otp")
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, "/auth/verify-otp")
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, "/auth/reset-password")
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, "/super-admin/login/request-otp")
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, "/super-admin/login/verify-otp")
                    .permitAll()
                    .requestMatchers(
                        HttpMethod.GET,
                        "/super-admin/panel",
                        "/super-admin/panel/",
                        "/super-admin/panel/**")
                    .permitAll()
                    .anyRequest()
                    .authenticated())
        .oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()))
        .addFilterAfter(mustChangePasswordFilter, BearerTokenAuthenticationFilter.class)
        .build();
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
}
