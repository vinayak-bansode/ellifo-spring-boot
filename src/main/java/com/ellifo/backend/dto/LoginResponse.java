package com.ellifo.backend.dto;

public record LoginResponse(String accessToken, String tokenType, long expiresIn) {}
