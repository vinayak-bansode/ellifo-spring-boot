package com.ellifo.backend.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class LocationService {
    private static final String API_URL = "https://api.countrystatecity.in/v1";

    private final ObjectMapper objectMapper;

    @Value("${app.locations.csc-api-key:}")
    private String cscApiKey;

    public List<Map<String, Object>> countries() {
        return load("countries.json", "/countries");
    }

    public List<Map<String, Object>> states(String countryCode) {
        String code = normalizeCode(countryCode);
        return load("states_" + code + ".json", "/countries/" + code + "/states");
    }

    public List<Map<String, Object>> cities(String countryCode, String stateCode) {
        String country = normalizeCode(countryCode);
        String state = normalizeCode(stateCode);
        return load("cities_" + country + "_" + state + ".json",
                "/countries/" + country + "/states/" + state + "/cities");
    }

    private List<Map<String, Object>> load(String filename, String endpoint) {
        ClassPathResource cached = new ClassPathResource("location_cache/" + filename);
        if (cached.exists()) {
            try (var input = cached.getInputStream()) {
                return objectMapper.readValue(input, new TypeReference<>() {
                });
            } catch (IOException exception) {
                throw new IllegalStateException("Could not read cached location data", exception);
            }
        }

        if (cscApiKey == null || cscApiKey.isBlank()) {
            return List.of();
        }

        return RestClient.create(API_URL)
                .get()
                .uri(endpoint)
                .header("X-CSCAPI-KEY", cscApiKey)
                .header("Accept", "application/json")
                .retrieve()
                .body(new org.springframework.core.ParameterizedTypeReference<>() {
                });
    }

    private String normalizeCode(String code) {
        if (code == null || !code.trim().matches("[A-Za-z]{2,3}")) {
            throw new IllegalArgumentException("A valid location code is required");
        }
        return code.trim().toUpperCase();
    }
}
