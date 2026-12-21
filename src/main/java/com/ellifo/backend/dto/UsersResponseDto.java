package com.ellifo.backend.dto;

import java.util.List;
import java.util.Map;

public record UsersResponseDto(boolean success, List<Map<String, Object>> users) {
}
