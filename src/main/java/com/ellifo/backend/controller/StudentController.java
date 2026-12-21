package com.ellifo.backend.controller;

import com.ellifo.backend.dto.StudentListResponseDto;
import com.ellifo.backend.repository.UserRepository;
import com.ellifo.backend.service.OrganizationDataService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import java.util.Map;

@RestController
public class StudentController extends OrganizationScopedController {
    private final OrganizationDataService dataService;
    private final com.ellifo.backend.service.StudentImportExportService importExportService;

    public StudentController(UserRepository users,
                             OrganizationDataService dataService,
                             com.ellifo.backend.service.StudentImportExportService importExportService) {
        super(users);
        this.dataService = dataService;
        this.importExportService = importExportService;
    }

    @GetMapping("/students")
    public StudentListResponseDto list(Authentication authentication) {
        var data = dataService.students(organizationId(authentication));
        return new StudentListResponseDto(true, null, data,
                Map.of("total", data.size(), "page", 1, "limit", data.size(), "totalPages", 1));
    }

    @PostMapping("/students/getStudentByClassid")
    public StudentListResponseDto listByStandard(Authentication authentication,
                                                 @RequestBody Map<String, Object> request) {
        Integer standardId = integer(request.get("standard_id"));
        if (standardId == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "standard_id is required");
        }
        Integer academicYearId = integer(request.get("academic_year_id"));
        var data = importExportService.studentsByStandard(
                organizationId(authentication), standardId, academicYearId);
        return new StudentListResponseDto(true, null, data,
                Map.of("total", data.size(), "page", 1, "limit", data.size(), "totalPages", 1));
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
