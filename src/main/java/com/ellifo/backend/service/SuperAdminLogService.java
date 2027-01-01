package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SuperAdminLogService {
  private static final int SCAN_BYTES = 1024 * 1024;
  private static final Pattern ENTRY = Pattern.compile(
      "^(\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2})\\s+(TRACE|DEBUG|INFO|WARN|ERROR)\\s+(.*?) - (.*)$");
  private static final Pattern IDENTITY = Pattern.compile(
      "\\[school=(.*?) schoolId=(\\S+) user=(.*?) userId=(\\S+) request=(\\S+) (.*?)\\]");
  private static final Pattern HTTP = Pattern.compile("HTTP (\\d+) \\| (\\S+) (.*?) \\| (\\d+) ms");
  private final Path directory;

  public SuperAdminLogService(@Value("${logging.file.name:logs/ellifo-spring.log}") String logFile,
      @Value("${app.super-admin.logs-directory:}") String logsDirectory) {
    directory = (logsDirectory.isBlank() ? Path.of(logFile).toAbsolutePath().getParent()
        : Path.of(logsDirectory).toAbsolutePath()).normalize();
  }

  public ApiResponseDto<?> files() {
    if (!Files.isDirectory(directory)) return ApiResponseDto.success(List.of());
    try (var paths = Files.list(directory)) {
      List<Map<String, Object>> files = new ArrayList<>();
      for (Path path : paths.sorted().toList()) {
        if (Files.isRegularFile(path) && !Files.isSymbolicLink(path) && isLog(path.getFileName().toString()))
          files.add(Map.of("name", path.getFileName().toString(), "size", Files.size(path)));
      }
      return ApiResponseDto.success(files);
    } catch (IOException ex) {
      throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not list log files", ex);
    }
  }

  public ApiResponseDto<?> read(String file, int limit, String level, String search,
      String email, String org, String type) {
    Path path = resolve(file);
    try (RandomAccessFile input = new RandomAccessFile(path.toFile(), "r")) {
      long size = input.length();
      long start = Math.max(0, size - SCAN_BYTES);
      input.seek(start);
      byte[] bytes = new byte[(int) (size - start)];
      input.readFully(bytes);
      String text = new String(bytes, StandardCharsets.UTF_8);
      if (start > 0) {
        int newline = text.indexOf('\n');
        text = newline < 0 ? "" : text.substring(newline + 1);
      }
      List<Map<String, Object>> entries = parse(text);
      Collections.reverse(entries);
      var matching = entries.stream()
          .filter(e -> blank(level) || level.equalsIgnoreCase(e.get("level").toString()))
          .filter(e -> blank(search) || e.toString().toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT)))
          .filter(e -> blank(email) || email.equalsIgnoreCase(meta(e).getOrDefault("email", "").toString()))
          .filter(e -> blank(org) || org.equals(meta(e).get("organization_id")))
          .filter(e -> blank(type) || type.equals(meta(e).get("type")))
          .limit(Math.max(1, Math.min(limit, 5000))).toList();
      return ApiResponseDto.success(matching).withExtra("entries", matching).withExtra("size", size)
          .withExtra("scannedBytes", bytes.length).withExtra("reachedStart", start == 0);
    } catch (IOException ex) {
      throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not read log file", ex);
    }
  }

  public Resource download(String file) {
    return new FileSystemResource(resolve(file));
  }

  private Path resolve(String file) {
    if (file == null || !isLog(file) || file.contains("/") || file.contains("\\") || file.contains(".."))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid log filename");
    Path path = directory.resolve(file).normalize();
    if (!path.getParent().equals(directory) || Files.isSymbolicLink(path) || !Files.isRegularFile(path))
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Log file not found");
    return path;
  }

  private boolean isLog(String name) {
    return !name.endsWith(".gz") && name.matches("[A-Za-z0-9_.-]+\\.log(?:[.-][A-Za-z0-9_-]+)*");
  }
  private boolean blank(String value) { return value == null || value.isBlank(); }

  @SuppressWarnings("unchecked")
  private Map<String, Object> meta(Map<String, Object> entry) {
    return (Map<String, Object>) entry.get("meta");
  }

  private List<Map<String, Object>> parse(String text) {
    List<Map<String, Object>> entries = new ArrayList<>();
    for (String line : text.split("\\R")) {
      var match = ENTRY.matcher(line);
      if (!match.matches()) {
        if (!entries.isEmpty()) {
          var previous = entries.get(entries.size() - 1);
          previous.put("message", previous.get("message") + "\n" + line);
        }
        continue;
      }
      Map<String, Object> meta = new LinkedHashMap<>();
      meta.put("type", "app");
      var identity = IDENTITY.matcher(match.group(3));
      if (identity.find()) {
        meta.put("school", identity.group(1)); meta.put("organization_id", identity.group(2));
        meta.put("email", identity.group(3)); meta.put("user_id", identity.group(4));
      }
      var http = HTTP.matcher(match.group(4));
      if (http.matches()) {
        meta.put("type", "request"); meta.put("status", Integer.parseInt(http.group(1)));
        meta.put("method", http.group(2)); meta.put("url", http.group(3)); meta.put("duration_ms", Long.parseLong(http.group(4)));
      }
      Map<String, Object> entry = new LinkedHashMap<>();
      entry.put("time", match.group(1)); entry.put("level", match.group(2).toLowerCase(Locale.ROOT));
      entry.put("message", match.group(4)); entry.put("meta", meta);
      entries.add(entry);
    }
    return entries;
  }
}
