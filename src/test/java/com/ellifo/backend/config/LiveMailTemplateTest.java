package com.ellifo.backend.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

class LiveMailTemplateTest {
  @TempDir Path directory;

  @Test
  void sameEngineReadsEmailEditsWithoutRestart() throws Exception {
    Path template = directory.resolve("mail/welcome.html");
    Files.createDirectories(template.getParent());
    Files.writeString(template, "<p>First email</p>");
    var engine = new SpringTemplateEngine();
    var resolver = new MailTemplateConfig()
        .mailTemplateResolver(directory.toUri().toString(), false);
    resolver.setApplicationContext(new org.springframework.context.support.StaticApplicationContext());
    engine.setTemplateResolver(resolver);
    assertThat(engine.process("mail/welcome", new Context())).contains("First email");
    Files.writeString(template, "<p>Updated email</p>");
    assertThat(engine.process("mail/welcome", new Context())).contains("Updated email");
  }
}
