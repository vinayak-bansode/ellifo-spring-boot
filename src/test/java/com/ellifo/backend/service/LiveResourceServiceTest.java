package com.ellifo.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LiveResourceServiceTest {
  @TempDir Path directory;

  @Test
  void templatesOverridePackagedCopiesAndReloadWithoutRecreatingServices() throws Exception {
    var resources = new LiveResourceService(directory.toString());
    var templates = new DocumentTemplateResourceService(resources);
    Path file = directory.resolve("templates/documents/report-cards/class-xi.html");
    Files.createDirectories(file.getParent());
    Files.writeString(file, "first design");
    assertThat(templates.exists("REPORT_CARD/class-xi")).isTrue();
    assertThat(templates.readHtml("REPORT_CARD/class-xi")).isEqualTo("first design");
    Files.writeString(file, "updated design");
    assertThat(templates.readHtml("report-cards/class-xi")).isEqualTo("updated design");
    Files.delete(file);
    assertThat(templates.readHtml("report-cards/class-xi")).contains("<html");
  }

  @Test
  void receiptAndIdCardTemplatesAlsoReload() throws Exception {
    var resources = new LiveResourceService(directory.toString());
    var templates = new DocumentTemplateResourceService(resources);
    for (String key : java.util.List.of("fee/fee_receipt", "id_card/id_card_1")) {
      Path file = directory.resolve("templates/" + key + ".html");
      Files.createDirectories(file.getParent());
      Files.writeString(file, "first");
      assertThat(templates.readHtml("templates/" + key)).isEqualTo("first");
      Files.writeString(file, "second");
      assertThat(templates.readHtml("templates/" + key)).isEqualTo("second");
    }
  }

  @Test
  void rejectsTraversalAndSymlinksOutsideResourceDirectory() throws Exception {
    var resources = new LiveResourceService(directory.resolve("web").toString());
    Files.createDirectories(directory.resolve("web/static"));
    Files.writeString(directory.resolve("secret.txt"), "private");
    Files.createSymbolicLink(directory.resolve("web/static/secret.css"), directory.resolve("secret.txt"));
    assertThatThrownBy(() -> resources.resolve("../secret.txt")).isInstanceOf(IOException.class);
    assertThatThrownBy(() -> resources.resolve("static/secret.css")).isInstanceOf(IOException.class);
    assertThatThrownBy(() -> resources.resolve("/etc/passwd")).isInstanceOf(IOException.class);
  }
}
