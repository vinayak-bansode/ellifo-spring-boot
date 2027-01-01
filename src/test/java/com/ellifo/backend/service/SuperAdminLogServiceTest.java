package com.ellifo.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.web.server.ResponseStatusException;

class SuperAdminLogServiceTest {
  @TempDir Path directory;

  @Test
  @SuppressWarnings("unchecked")
  void readsNewestFirstWithIdentityFiltersAndMultilineErrors() throws Exception {
    Files.writeString(directory.resolve("app.log"), """
        2027-01-01 15:43:52 INFO  c.e.Filter [school=Example School schoolId=5 user=admin@example.com userId=29 request=GET /attendance] - HTTP 200 | GET /attendance | 24 ms
        2027-01-01 15:43:53 ERROR c.e.Service [school=Example School schoolId=5 user=admin@example.com userId=29 request=POST /attendance] - Save failed
        java.lang.IllegalStateException: fixture
          at example.Service.save(Service.java:10)
        """);
    var service = new SuperAdminLogService("unused", directory.toString());
    var all = (List<Map<String, Object>>) service.read("app.log", 200, null, null, null, null, null).data();
    assertThat(all).hasSize(2);
    assertThat(all.get(0).get("message").toString()).contains("Save failed", "IllegalStateException");
    var filtered = (List<Map<String, Object>>) service.read("app.log", 200, "info", "/attendance",
        "admin@example.com", "5", "request").data();
    assertThat(filtered).hasSize(1);
    assertThat((Map<String, Object>) filtered.get(0).get("meta"))
        .containsEntry("status", 200).containsEntry("duration_ms", 24L);
    assertThat((List<?>) service.read("app.log", 200, null, null, "other@example.com", null, null).data()).isEmpty();
    assertThat((List<?>) service.read("app.log", 200, null, null, null, null, "app").data()).hasSize(1);
  }

  @Test
  void listsAndDownloadsOnlyLogFilesInsideTheConfiguredDirectory() throws Exception {
    Files.writeString(directory.resolve("app.log"), "fixture");
    Files.writeString(directory.resolve("secrets.txt"), "not a log");
    var service = new SuperAdminLogService("unused", directory.toString());
    assertThat((List<?>) service.files().data()).hasSize(1);
    assertThat(service.download("app.log").getContentAsString(java.nio.charset.StandardCharsets.UTF_8)).isEqualTo("fixture");
    for (String file : List.of("../app.log", "..\\app.log", "secrets.txt", "missing.log")) {
      assertThatThrownBy(() -> service.download(file)).isInstanceOf(ResponseStatusException.class);
    }
  }
}
