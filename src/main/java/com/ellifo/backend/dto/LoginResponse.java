package com.ellifo.backend.dto;

import java.util.List;
import java.util.Map;

public record LoginResponse(
        boolean success,
        String message,
        String token,
        String refreshToken,
        Map<String, Object> user,
        Map<String, Object> organization,
        boolean requiresOrganizationSelection,
        List<Map<String, Object>> organizations
) {
    public String accessToken() {
        return token;
    }

    public static LoginResponse failed(String message) {
        return new LoginResponse(false, message, null, null, null, null, false, null);
    }

    public static LoginResponse tokens(String token, String refreshToken) {
        return new LoginResponse(true, null, token, refreshToken, null, null, false, null);
    }

    public static LoginResponse selection(List<Map<String, Object>> organizations) {
        return new LoginResponse(true, null, null, null, null, null, true, organizations);
    }
}
