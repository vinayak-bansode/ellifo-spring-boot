package com.ellifo.backend.controller;

import com.ellifo.backend.component.PdfComponent;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.repository.StandardRepository;
import com.ellifo.backend.repository.StudentStandardRepository;
import com.ellifo.backend.repository.UserRepository;
import com.ellifo.backend.service.StudentImportExportService;
import com.github.jknack.handlebars.Handlebars;
import com.github.jknack.handlebars.Template;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Base64;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@RestController
@RequiredArgsConstructor
public class PdfGenerationController {
    private final PdfComponent pdfComponent;
    private final StudentImportExportService studentService;
    private final StandardRepository standardRepository;
    private final StudentStandardRepository studentStandardRepository;
    private final UserRepository userRepository;
    private final Handlebars handlebars = new Handlebars();

    @PostMapping("/pdf-generation/id-cards/bulk")
    @Transactional(readOnly = true)
    public ApiResponseDto<Map<String, Object>> generateClassIdCards(Authentication authentication,
                                                                    @RequestBody Map<String, Object> request) {
        User user = userRepository.findById(Integer.valueOf(authentication.getName())).orElseThrow();
        Integer organizationId = user.getOrganization() == null ? null : user.getOrganization().getId();
        Integer standardId = integer(request.get("standard_id"));
        if (standardId == null) {
            throw new ResponseStatusException(BAD_REQUEST, "standard_id is required");
        }
        var standard = standardRepository.findByIdAndOrganization_Id(standardId, organizationId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Standard not found"));
        List<Map<String, Object>> students = studentService.studentsByStandard(
                organizationId, standardId, null);
        Integer selectedStudentId = integer(request.get("student_id"));
        if (selectedStudentId != null) {
            students = students.stream()
                    .filter(student -> selectedStudentId.equals(integer(student.get("id"))))
                    .toList();
        }
        if (students.isEmpty()) {
            throw new ResponseStatusException(BAD_REQUEST, "No students found in this class");
        }

        String templateName = text(request.get("template_name"));
        byte[] pdf = generatePdf(user, standard, students, templateName);
        return pdfResponse(pdf, students.size());
    }

    @PostMapping("/pdf-generation/generate-single-server")
    @Transactional(readOnly = true)
    public ApiResponseDto<Map<String, Object>> generateSingleIdCard(Authentication authentication,
                                                                    @RequestBody Map<String, Object> request) {
        User user = userRepository.findById(Integer.valueOf(authentication.getName())).orElseThrow();
        Integer organizationId = user.getOrganization() == null ? null : user.getOrganization().getId();
        Integer studentId = integer(request.get("studentId"));
        String templateType = text(request.get("templateType"));
        if (studentId == null || !"ID_CARD".equalsIgnoreCase(templateType)) {
            throw new ResponseStatusException(BAD_REQUEST, "studentId and ID_CARD templateType are required");
        }

        var mapping = studentStandardRepository
                .findAllByStudent_IdAndOrganization_IdOrderByIdDesc(studentId, organizationId)
                .stream()
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Student class not found"));
        var standard = mapping.getStandard();
        List<Map<String, Object>> students = studentService.studentsByStandard(
                        organizationId, standard.getId(), mapping.getAcademicYear().getId()).stream()
                .filter(student -> studentId.equals(integer(student.get("id"))))
                .toList();
        byte[] pdf = generatePdf(user, standard, students, text(request.get("templateName")));
        return pdfResponse(pdf, students.size());
    }

    private byte[] generatePdf(User user, com.ellifo.backend.entity.Standard standard,
                               List<Map<String, Object>> students, String templateName) {
        String html = renderCardsHtml(templateName, user, standard, students);
        return pdfComponent.generate(html, Map.of());
    }

    private ApiResponseDto<Map<String, Object>> pdfResponse(byte[] pdf, int cardCount) {
        String dataUrl = "data:application/pdf;base64," + Base64.getEncoder().encodeToString(pdf);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("public_url", dataUrl);
        result.put("file_path", dataUrl);
        result.put("cards", cardCount);
        return ApiResponseDto.success("Generated " + cardCount + " ID cards", result);
    }

    private String renderCardsHtml(String templateName, User user,
                                   com.ellifo.backend.entity.Standard standard,
                                   List<Map<String, Object>> students) {
        String designName = templateName == null || templateName.isBlank()
                ? "school_id_card" : templateName.substring(templateName.lastIndexOf('/') + 1);
        designName = designName.replaceFirst("\\.html$", "");
        if (!designName.matches("[A-Za-z0-9_-]+")) {
            throw new ResponseStatusException(BAD_REQUEST, "Invalid ID card template name");
        }

        String design;
        try {
            design = new String(new ClassPathResource("templates/id_card/" + designName + ".html")
                    .getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new ResponseStatusException(NOT_FOUND, "ID card template not found");
        }

        StringBuilder styles = new StringBuilder();
        Matcher styleMatcher = Pattern.compile("(?is)<style[^>]*>(.*?)</style>").matcher(design);
        while (styleMatcher.find()) styles.append(styleMatcher.group(1)).append('\n');
        Matcher bodyMatcher = Pattern.compile("(?is)<body[^>]*>(.*?)</body>").matcher(design);
        if (!bodyMatcher.find()) {
            throw new ResponseStatusException(BAD_REQUEST, "ID card template has no body");
        }
        String body = bodyMatcher.group(1);
        Map<String, Object> school = schoolData(user);
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("academicYear", standard.getAcademicYear() == null
                ? "" : standard.getAcademicYear().getName());
        Map<String, Object> signatures = new LinkedHashMap<>();
        signatures.put("principal", user.getOrganization().getPrincipalSignatureUrl());
        StringBuilder cards = new StringBuilder();
        for (Map<String, Object> student : students) {
            Map<String, Object> studentData = new LinkedHashMap<>(student);
            studentData.put("name", join(student.get("first_name"), student.get("middle_name"),
                    student.get("last_name")));
            studentData.put("guardian_name", student.get("parent_name"));
            Map<String, Object> context = new LinkedHashMap<>();
            context.put("school", school);
            context.put("student", studentData);
            context.put("report", report);
            context.put("signatures", signatures);
            context.put("qrCodeDataUrl", "");
            try {
                Template compiled = handlebars.compileInline(body);
                cards.append("<section class='id-card-page'>")
                        .append(compiled.apply(context))
                        .append("</section>");
            } catch (IOException exception) {
                throw new ResponseStatusException(BAD_REQUEST, "Could not render the selected ID card template");
            }
        }
        return "<!doctype html><html><head><meta charset='utf-8'><style>" + styles +
                "@page{size:A4;margin:10mm}.id-card-page{page-break-after:always;break-after:page}" +
                ".id-card-page:last-child{page-break-after:auto;break-after:auto}</style></head><body>" +
                cards + "</body></html>";
    }

    private Map<String, Object> schoolData(User user) {
        var organization = user.getOrganization();
        Map<String, Object> school = new LinkedHashMap<>();
        school.put("name", organization.getName());
        school.put("address", organization.getAddress());
        school.put("phone", organization.getPhone());
        school.put("email", organization.getEmail());
        school.put("logo", organization.getLogoUrl());
        return school;
    }

    private String join(Object first, Object middle, Object last) {
        return List.of(text(first), text(middle), text(last)).stream()
                .filter(value -> !value.isBlank()).collect(java.util.stream.Collectors.joining(" "));
    }

    private String text(Object value) {
        return value == null ? "" : value.toString();
    }

    private Integer integer(Object value) {
        if (value instanceof Number number) return number.intValue();
        try {
            return value == null ? null : Integer.valueOf(value.toString());
        } catch (NumberFormatException exception) {
            return null;
        }
    }
}
