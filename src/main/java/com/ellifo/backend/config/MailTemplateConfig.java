package com.ellifo.backend.config;

import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.thymeleaf.spring6.templateresolver.SpringResourceTemplateResolver;

/** Email templates keep their own resource root alongside the product page resolver. */
@Configuration
public class MailTemplateConfig {
  @Bean
  SpringResourceTemplateResolver mailTemplateResolver() {
    var resolver = new SpringResourceTemplateResolver();
    resolver.setPrefix("classpath:/templates/");
    resolver.setSuffix(".html");
    resolver.setCharacterEncoding(StandardCharsets.UTF_8.name());
    resolver.setTemplateMode("HTML");
    resolver.setResolvablePatterns(Set.of("mail/*"));
    resolver.setCheckExistence(true);
    resolver.setOrder(0);
    return resolver;
  }
}
