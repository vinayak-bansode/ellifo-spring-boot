package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.dto.PublicFormSubmissionDto;
import com.ellifo.backend.service.PublicPortalService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/public")
@RequiredArgsConstructor
public class PublicController {
    private final PublicPortalService service;

    @GetMapping("/tenant/resolve")
    public ApiResponseDto<?> resolveTenant(@RequestParam String slug) { return service.resolveTenant(slug); }

    @GetMapping("/enquiry/{publicToken}")
    public ApiResponseDto<?> enquiryForm(@PathVariable String publicToken) { return service.form(publicToken, "ENQUIRY_FORM"); }
    @PostMapping("/enquiry/{publicToken}")
    public ApiResponseDto<?> submitEnquiry(@PathVariable String publicToken, @RequestBody PublicFormSubmissionDto body) {
        return service.submitEnquiry(publicToken, body);
    }
    @GetMapping("/admission/{publicToken}")
    public ApiResponseDto<?> admissionForm(@PathVariable String publicToken) { return service.form(publicToken, "ADMISSION_FORM"); }
    @PostMapping("/admission/{publicToken}")
    public ApiResponseDto<?> submitAdmission(@PathVariable String publicToken, @RequestBody PublicFormSubmissionDto body) {
        return service.submitAdmission(publicToken, body);
    }
}
