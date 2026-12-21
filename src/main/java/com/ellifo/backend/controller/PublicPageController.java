package com.ellifo.backend.controller;

import com.ellifo.backend.service.PublicDocumentVerificationService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/public")
@RequiredArgsConstructor
public class PublicPageController {
    private final PublicDocumentVerificationService verificationService;

    @GetMapping("/enquiry/{publicToken}/form")
    public String enquiryForm(@PathVariable String publicToken, Model model) {
        model.addAttribute("publicToken", publicToken);
        model.addAttribute("formType", "enquiry");
        return "public/form";
    }

    @GetMapping("/admission/{publicToken}/form")
    public String admissionForm(@PathVariable String publicToken, Model model) {
        model.addAttribute("publicToken", publicToken);
        model.addAttribute("formType", "admission");
        return "public/form";
    }

    @GetMapping("/verify/{token}")
    public String verifyDocument(@PathVariable String token, Model model, HttpServletResponse response) {
        try {
            model.addAttribute("verification", verificationService.verify(token));
            model.addAttribute("notFound", false);
        } catch (org.springframework.web.server.ResponseStatusException exception) {
            if (exception.getStatusCode().value() != 404) throw exception;
            model.addAttribute("notFound", true);
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        }
        return "public/verify";
    }
}
