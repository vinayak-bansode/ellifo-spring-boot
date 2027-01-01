package com.ellifo.backend.config;

import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.springframework.context.annotation.Bean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.thymeleaf.spring6.templateresolver.SpringResourceTemplateResolver;

/** Resource templates keep their own root alongside the product page resolver. */
@Configuration
public class MailTemplateConfig {
  @Bean
  SpringResourceTemplateResolver mailTemplateResolver(
      @Value("${app.templates.location:classpath:/templates/}") String location,
      @Value("${spring.thymeleaf.cache:true}") boolean cache) {
    var resolver = new SpringResourceTemplateResolver();
    resolver.setPrefix(location);
    resolver.setCacheable(cache);
    resolver.setSuffix(".html");
    resolver.setCharacterEncoding(StandardCharsets.UTF_8.name());
    resolver.setTemplateMode("HTML");
    resolver.setResolvablePatterns(Set.of("mail/*", "super-admin/*", "public/*", "error"));
    resolver.setCheckExistence(true);
    resolver.setOrder(0);
    return resolver;
  }
}
