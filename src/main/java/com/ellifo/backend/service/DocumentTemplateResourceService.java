package com.ellifo.backend.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

@Service
public class DocumentTemplateResourceService {
  private final LiveResourceService resources;

  public DocumentTemplateResourceService() {
    this(new LiveResourceService());
  }

  @Autowired
  public DocumentTemplateResourceService(LiveResourceService resources) {
    this.resources = resources;
  }

  @Value("${app.storage.template-dir:}")
  private String externalTemplateDirectory;

  public boolean exists(String key) {
    String relative = safeName(key);
    if (relative == null) return false;
    for (String packaged : packagedCandidates(relative)) {
      try {
        if (resources.resolve(packaged).exists()) return true;
      } catch (IOException exception) {
        return false;
      }
    }
    Path external = externalPath(relative);
    return external != null && Files.isRegularFile(external);
  }

  public String readHtml(String key) throws IOException {
    String relative = safeName(key);
    if (relative == null) throw new IOException("Invalid template name");
    // Check all external aliases before falling back to any packaged template.
    for (String packaged : packagedCandidates(relative)) {
      var resource = resources.external(packaged);
      if (resource != null) return resources.readHtml(packaged);
    }
    Path external = externalPath(relative);
    if (external != null && Files.isRegularFile(external))
      return Files.readString(external, StandardCharsets.UTF_8);
    for (String packaged : packagedCandidates(relative)) {
      if (new ClassPathResource(packaged).exists()) return resources.readHtml(packaged);
    }
    throw new IOException("PDF template not found");
  }

  private java.util.List<String> packagedCandidates(String relative) {
    String normalized = relative;
    if (normalized.regionMatches(true, 0, "REPORT_CARD/", 0, "REPORT_CARD/".length()))
      normalized = "report-cards/" + normalized.substring("REPORT_CARD/".length());
    if (normalized.startsWith("templates/")) return java.util.List.of(withHtml(normalized));
    String documentsPath = withHtml("templates/documents/" + normalized);
    if (normalized.startsWith("id_card/"))
      return java.util.List.of(documentsPath, withHtml("templates/" + normalized));
    return java.util.List.of(documentsPath);
  }

  private String withHtml(String path) {
    return path.endsWith(".html") ? path : path + ".html";
  }

  private Path externalPath(String relative) {
    if (externalTemplateDirectory == null || externalTemplateDirectory.isBlank()) return null;
    try {
      Path root = Path.of(externalTemplateDirectory).toAbsolutePath().normalize();
      Path file =
          root.resolve(relative.endsWith(".html") ? relative : relative + ".html").normalize();
      return file.startsWith(root) ? file : null;
    } catch (RuntimeException exception) {
      return null;
    }
  }

  private String safeName(String key) {
    if (key == null) return null;
    String relative = key.replace('\\', '/').trim();
    if (relative.isBlank() || relative.startsWith("/") || relative.contains("..")) return null;
    return relative;
  }
}
