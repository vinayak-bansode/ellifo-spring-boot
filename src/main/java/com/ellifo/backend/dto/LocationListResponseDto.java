package com.ellifo.backend.dto;

import java.util.List;
import java.util.Map;

public record LocationListResponseDto(
        boolean success,
        int count,
        List<Map<String, Object>> data,
        String message
) {
    public static LocationListResponseDto success(List<Map<String, Object>> data) {
        return new LocationListResponseDto(true, data.size(), data, null);
    }
}
