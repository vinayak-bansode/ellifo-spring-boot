package com.ellifo.backend.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

/** Reads trusted deployment resources afresh, preferring external files to the JAR. */
@Service
public class LiveResourceService {
  private final Path root;

  public LiveResourceService() {
    this("");
  }

  @Autowired
  public LiveResourceService(@Value("${app.resources.directory:}") String directory) {
    root = directory.isBlank() ? null : Path.of(directory).toAbsolutePath().normalize();
  }

  public Resource external(String name) throws IOException {
    if (name == null || name.contains("\\") || name.startsWith("/"))
      throw new IOException("Invalid resource path");
    Path relative = Path.of(name).normalize();
    if (relative.isAbsolute() || relative.startsWith(".."))
      throw new IOException("Invalid resource path");
    if (root == null) return null;
    Path file = root.resolve(relative).normalize();
    if (!file.startsWith(root)) throw new IOException("Invalid resource path");
    if (!Files.isRegularFile(file)) return null;
    if (!file.toRealPath().startsWith(root.toRealPath()))
      throw new IOException("Resource escapes deployment directory");
    return new FileSystemResource(file);
  }

  public Resource resolve(String name) throws IOException {
    Resource external = external(name);
    return external != null ? external : new ClassPathResource(name);
  }

  public String readHtml(String name) throws IOException {
    try (var input = resolve(name).getInputStream()) {
      return new String(input.readAllBytes(), StandardCharsets.UTF_8);
    }
  }
}
