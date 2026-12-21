package com.ellifo.backend.controller;

import com.ellifo.backend.service.OrganizationConfigurationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/configs")
public class OrganizationConfigurationController {
    private final OrganizationConfigurationService configurationService;

    @GetMapping("/type/{configType}")
    public Map<String, Object> byType(@PathVariable String configType) {
        return configurationService.getByType(configType);
    }
}
