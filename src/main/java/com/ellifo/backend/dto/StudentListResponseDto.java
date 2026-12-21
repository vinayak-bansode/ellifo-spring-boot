package com.ellifo.backend.dto;

import java.util.List;
import java.util.Map;

public record StudentListResponseDto(boolean success, String message, List<Map<String, Object>> data,
                                     Map<String, Object> pagination) {
}
