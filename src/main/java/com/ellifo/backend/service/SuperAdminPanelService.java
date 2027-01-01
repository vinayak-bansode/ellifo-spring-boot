package com.ellifo.backend.service;

import com.ellifo.backend.constants.ContactEnquiryStatus;
import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.ContactEnquiry;
import com.ellifo.backend.entity.DocTemplate;
import com.ellifo.backend.repository.ContactEnquiryRepository;
import com.ellifo.backend.repository.DocTemplateRepository;
import com.ellifo.backend.repository.GeneratedDocumentRepository;
import com.ellifo.backend.repository.OrganizationRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class SuperAdminPanelService {
  private final ContactEnquiryRepository enquiries;
  private final DocTemplateRepository templates;
  private final GeneratedDocumentRepository generatedDocuments;
  private final OrganizationRepository organizations;
  private final DocumentTemplateResourceService templateResources;
  private final ResourcePatternResolver resourceResolver;
  private final PlatformAdminMessageService messages;

  @Value("${app.resources.directory:}")
  private String resourcesDirectory;

  @Transactional(readOnly = true)
  public ApiResponseDto<?> contactEnquiries(String search, String status, String source) {
    String q = norm(search);
    String statusFilter = norm(status);
    String sourceFilter = norm(source);
    List<ContactEnquiry> rows = enquiries.findAll(Sort.by(Sort.Direction.DESC, "createdAt")).stream()
        .filter(e -> statusFilter.isEmpty() || e.getStatus().name().equalsIgnoreCase(statusFilter))
        .filter(e -> sourceFilter.isEmpty() || Objects.toString(e.getSource(), "").equalsIgnoreCase(sourceFilter))
        .filter(e -> q.isEmpty() || contains(e.getName(), q) || contains(e.getEmail(), q)
            || contains(e.getPhone(), q) || contains(e.getSubject(), q) || contains(e.getMessage(), q)
            || contains(e.getOrganizationName(), q) || contains(e.getCity(), q))
        .toList();
    List<String> sources = enquiries.findAll().stream().map(ContactEnquiry::getSource)
        .filter(Objects::nonNull).distinct().sorted(String.CASE_INSENSITIVE_ORDER).toList();
    var followups = messages.followups(rows.stream().map(ContactEnquiry::getId).toList());
    List<Map<String, Object>> data = rows.stream().map(e -> {
      var row = enquiryMap(e);
      row.put("followups", followups.get(e.getId()));
      return row;
    }).toList();
    return ApiResponseDto.success("Contact enquiries loaded", data).withExtra("sources", sources);
  }

  @Transactional
  public ApiResponseDto<?> saveContactEnquiry(Integer id, Map<String, Object> body) {
    ContactEnquiry e = id == null ? new ContactEnquiry() : enquiries.findById(id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contact enquiry not found"));
    if (body.containsKey("name")) e.setName(string(body, "name"));
    if (body.containsKey("email")) e.setEmail(string(body, "email"));
    if (body.containsKey("phone")) e.setPhone(string(body, "phone"));
    if (body.containsKey("subject")) e.setSubject(string(body, "subject"));
    if (body.containsKey("message")) e.setMessage(string(body, "message"));
    if (body.containsKey("organization_name")) e.setOrganizationName(string(body, "organization_name"));
    if (body.containsKey("city")) e.setCity(string(body, "city"));
    if (body.containsKey("address")) e.setAddress(string(body, "address"));
    if (body.containsKey("maps_url")) e.setMapsUrl(string(body, "maps_url"));
    if (body.containsKey("source")) e.setSource(string(body, "source"));
    if (body.containsKey("status")) e.setStatus(parseStatus(string(body, "status")));
    if (body.get("extra_data") instanceof Map<?, ?> extra) {
      Map<String, Object> values = new LinkedHashMap<>();
      extra.forEach((k, v) -> values.put(String.valueOf(k), v));
      e.setExtraData(values);
    }
    if (e.getName() == null || e.getName().isBlank())
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name is required");
    ContactEnquiry saved = enquiries.save(e);
    return ApiResponseDto.success(id == null ? "Contact enquiry created" : "Contact enquiry updated", enquiryMap(saved));
  }

  @Transactional
  public ApiResponseDto<?> updateContactEnquiryStatus(Integer id, Map<String, Object> body) {
    ContactEnquiry e = enquiries.findById(id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contact enquiry not found"));
    e.setStatus(parseStatus(string(body, "status")));
    return ApiResponseDto.success("Contact enquiry status updated", enquiryMap(enquiries.save(e)));
  }

  @Transactional
  public ApiResponseDto<?> deleteContactEnquiry(Integer id) {
    if (!enquiries.existsById(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Contact enquiry not found");
    enquiries.deleteById(id);
    return ApiResponseDto.success("Contact enquiry deleted", Map.of("id", id));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> templateOptions() {
    List<Map<String, String>> types = List.of(
        type("REPORT_CARD", "Report Card"), type("ID_CARD", "ID Card"), type("LC", "Leaving Certificate"),
        type("BF", "Bonafide Certificate"), type("CERTIFICATE", "Certificate"));
    Map<String, List<String>> files = new LinkedHashMap<>();
    for (Map<String, String> type : types) files.put(type.get("type"), findTemplateFiles(type.get("type")));
    List<Map<String, Object>> orgs = organizations.findAll(Sort.by("name")).stream()
        .filter(o -> o.isActive() && o.getDeletedAt() == null)
        .map(o -> Map.<String, Object>of("id", o.getId(), "name", o.getName())).toList();
    return ApiResponseDto.success(Map.of("types", types, "files", files, "organizations", orgs));
  }

  @Transactional(readOnly = true)
  public ApiResponseDto<?> templates(String search, String type, String organization) {
    String q = norm(search);
    String typeFilter = norm(type);
    String scope = norm(organization);
    List<Map<String, Object>> data = templates.findAll(Sort.by(Sort.Direction.DESC, "createdAt")).stream()
        .filter(t -> typeFilter.isEmpty() || t.getType().equalsIgnoreCase(typeFilter))
        .filter(t -> scope.isEmpty() || ("global".equalsIgnoreCase(scope) ? t.getOrganizationId() == null
            : Objects.equals(t.getOrganizationId(), parseInteger(scope))))
        .filter(t -> q.isEmpty() || contains(t.getTitle(), q) || contains(t.getDisplayName(), q)
            || contains(t.getCategory(), q) || contains(t.getDescription(), q))
        .map(this::templateMap).toList();
    return ApiResponseDto.success("Templates loaded", data);
  }

  @Transactional
  public ApiResponseDto<?> saveTemplate(Integer id, Map<String, Object> body) {
    DocTemplate t = id == null ? new DocTemplate() : templates.findById(id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Template not found"));
    String title = string(body, "title");
    String type = string(body, "type");
    String displayName = string(body, "display_name");
    String category = string(body, "category");
    if (title == null || title.isBlank() || type == null || type.isBlank() || displayName == null || displayName.isBlank()
        || category == null || category.isBlank())
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Title, type, display name, and category are required");
    if (!findTemplateFiles(type).contains(title))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Template design file does not exist for this type");
    Integer organizationId = parseInteger(string(body, "organization_id"));
    if (organizationId != null && organizations.findById(organizationId).isEmpty())
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Organization not found");
    t.setTitle(title);
    t.setType(type.toUpperCase(Locale.ROOT));
    t.setDisplayName(displayName);
    t.setCategory(category);
    t.setDescription(string(body, "description"));
    t.setImageUrl(string(body, "image_url"));
    t.setStatus("INACTIVE".equalsIgnoreCase(string(body, "status")) ? "INACTIVE" : "ACTIVE");
    t.setPremium(Boolean.parseBoolean(string(body, "is_premium")));
    t.setTags(stringList(body.get("tags")));
    t.setOrganizationId(organizationId);
    if (id == null) t.setCreatedAt(Instant.now());
    t.setUpdatedAt(Instant.now());
    DocTemplate saved = templates.save(t);
    return ApiResponseDto.success(id == null ? "Template created" : "Template updated", templateMap(saved));
  }

  @Transactional
  public ApiResponseDto<?> deleteTemplate(Integer id) {
    DocTemplate t = templates.findById(id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Template not found"));
    templates.delete(t);
    return ApiResponseDto.success("Template deleted", Map.of("id", id));
  }

  public ApiResponseDto<?> previewTemplate(String type, String file) {
    if (!findTemplateFiles(type).contains(file))
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Template design file not found");
    try {
      String html = templateResources.readHtml(templateKey(type, file));
      return ApiResponseDto.success("Template preview loaded", null).withExtra("html", html);
    } catch (IOException ex) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Template design file not found");
    }
  }

  private Map<String, Object> enquiryMap(ContactEnquiry e) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", e.getId()); m.put("name", e.getName()); m.put("email", e.getEmail()); m.put("phone", e.getPhone());
    m.put("subject", e.getSubject()); m.put("message", e.getMessage()); m.put("organization_name", e.getOrganizationName());
    m.put("city", e.getCity()); m.put("address", e.getAddress()); m.put("maps_url", e.getMapsUrl());
    m.put("source", e.getSource()); m.put("status", e.getStatus().name()); m.put("created_at", e.getCreatedAt());
    m.put("updated_at", e.getUpdatedAt()); m.put("followups", null);
    return m;
  }

  private Map<String, Object> templateMap(DocTemplate t) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", t.getId()); m.put("title", t.getTitle()); m.put("display_name", t.getDisplayName()); m.put("type", t.getType());
    m.put("category", t.getCategory()); m.put("description", t.getDescription()); m.put("image_url", t.getImageUrl());
    m.put("status", t.getStatus()); m.put("organization_id", t.getOrganizationId());
    m.put("organization_name", t.getOrganizationId() == null ? null : organizations.findById(t.getOrganizationId()).map(o -> o.getName()).orElse(null));
    m.put("is_premium", Boolean.TRUE.equals(t.getPremium())); m.put("tags", t.getTags() == null ? List.of() : t.getTags());
    m.put("file_missing", !templateResources.exists(templateKey(t.getType(), t.getTitle())));
    m.put("generated_count", generatedDocuments.countByTemplateId(t.getId()));
    return m;
  }

  private List<String> findTemplateFiles(String type) {
    String folder = templateFolder(type);
    List<String> result = new ArrayList<>();
    if (resourcesDirectory != null && !resourcesDirectory.isBlank()) {
      Path dir = Path.of(resourcesDirectory).resolve("templates/documents").resolve(folder).normalize();
      try (var paths = Files.list(dir)) {
        paths.filter(Files::isRegularFile).map(p -> p.getFileName().toString())
            .filter(n -> n.endsWith(".html")).map(n -> n.substring(0, n.length() - 5)).forEach(result::add);
      } catch (IOException | RuntimeException ignored) { }
    }
    if (result.isEmpty()) {
      try {
        Resource[] found = resourceResolver.getResources("classpath*:templates/documents/" + folder + "/*.html");
        for (Resource r : found) {
          String name = r.getFilename();
          if (name != null && name.endsWith(".html")) result.add(name.substring(0, name.length() - 5));
        }
      } catch (IOException ignored) { }
    }
    result.sort(Comparator.naturalOrder());
    return result;
  }

  private String templateKey(String type, String file) {
    if (type == null || file == null || !type.matches("[A-Za-z0-9_-]+") || !file.matches("[A-Za-z0-9._-]+") || file.contains(".."))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid template file");
    return type.toUpperCase(Locale.ROOT) + "/" + file + ".html";
  }

  private String templateFolder(String type) {
    if (type == null) return "";
    return switch (type.toUpperCase(Locale.ROOT)) {
      case "REPORT_CARD" -> "report-cards";
      case "ID_CARD" -> "id_card";
      default -> type.toLowerCase(Locale.ROOT);
    };
  }

  private ContactEnquiryStatus parseStatus(String value) {
    try { return ContactEnquiryStatus.valueOf(Objects.toString(value, "").trim().toUpperCase(Locale.ROOT)); }
    catch (IllegalArgumentException ex) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid enquiry status"); }
  }

  private Map<String, String> type(String type, String label) { return Map.of("type", type, "label", label); }
  private String norm(String value) { return value == null ? "" : value.trim().toLowerCase(Locale.ROOT); }
  private boolean contains(String value, String query) { return value != null && value.toLowerCase(Locale.ROOT).contains(query); }
  private String string(Map<String, Object> body, String key) { Object value = body.get(key); return value == null ? null : String.valueOf(value); }
  private Integer parseInteger(String value) {
    if (value == null || value.isBlank()) return null;
    try { return Integer.valueOf(value); } catch (NumberFormatException ex) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid organization id"); }
  }
  private List<String> stringList(Object value) {
    if (!(value instanceof List<?> list)) return List.of();
    return list.stream().filter(Objects::nonNull).map(String::valueOf).toList();
  }
}
