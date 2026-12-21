package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.UserRepository;
import com.ellifo.backend.service.StudentImportExportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequiredArgsConstructor
public class StudentImportExportController {
    private static final MediaType XLSX_MEDIA_TYPE = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    );

    private final StudentImportExportService importExportService;
    private final UserRepository userRepository;

    @GetMapping("/student-import-export/template/{standardId}")
    public ResponseEntity<byte[]> downloadTemplate(Authentication authentication,
                                                   @PathVariable Integer standardId) {
        Integer organizationId = organizationId(authentication);
        byte[] workbook = importExportService.template(organizationId, standardId);
        return attachment(workbook, "student_template_" + standardId + ".xlsx");
    }

    @GetMapping("/student-import-export/export/{standardId}")
    public ResponseEntity<byte[]> exportStudents(Authentication authentication,
                                                 @PathVariable Integer standardId) {
        Integer organizationId = organizationId(authentication);
        byte[] workbook = importExportService.export(organizationId, standardId);
        return attachment(workbook, "students_export_" + standardId + ".xlsx");
    }

    @PostMapping(value = "/student-import-export/import/{standardId}",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponseDto<Map<String, Object>> importStudents(Authentication authentication,
                                                               @PathVariable Integer standardId,
                                                               @RequestParam("file") MultipartFile file) {
        Map<String, Object> result = importExportService.importStudents(
                organizationId(authentication), standardId, file);
        return ApiResponseDto.success("Student import completed", result);
    }

    private Integer organizationId(Authentication authentication) {
        User user = userRepository.findById(Integer.valueOf(authentication.getName())).orElseThrow();
        if (user.getOrganization() == null) {
            throw new IllegalStateException("User has no organization");
        }
        return user.getOrganization().getId();
    }

    private ResponseEntity<byte[]> attachment(byte[] bytes, String filename) {
        return ResponseEntity.ok()
                .contentType(XLSX_MEDIA_TYPE)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .body(bytes);
    }
}
