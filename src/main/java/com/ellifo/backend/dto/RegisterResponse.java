package com.ellifo.backend.dto;

import java.util.Map;

public record RegisterResponse(
        boolean success,
        Map<String, Object> organization,
        String message,
        Map<String, Object> user,
        String token,
        String refreshToken) {
}
