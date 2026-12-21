package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import com.fasterxml.jackson.annotation.JsonIgnore;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Collections;

/**
 * Standard API envelope with optional top-level endpoint fields such as count
 * or pagination.
 */
public record ApiResponseDto<T>(boolean success, String message, T data,
        @JsonIgnore Map<String, Object> extraProperties) {

    public ApiResponseDto(boolean success, String message, T data) {
        this(success, message, data, Map.of());
    }

    public ApiResponseDto {
        extraProperties = extraProperties == null ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(extraProperties));
    }

    public static <T> ApiResponseDto<T> success(String message, T data) {
        return new ApiResponseDto<>(true, message, data);
    }

    public static <T> ApiResponseDto<T> success(T data) {
        return new ApiResponseDto<>(true, null, data);
    }

    public ApiResponseDto<T> withExtra(String key, Object value) {
        if ("success".equals(key) || "message".equals(key) || "data".equals(key)) {
            throw new IllegalArgumentException("Extra response keys cannot replace success, message, or data");
        }
        Map<String, Object> extras = new LinkedHashMap<>(extraProperties);
        extras.put(key, value);
        return new ApiResponseDto<>(success, message, data, extras);
    }

    public ApiResponseDto<T> withExtras(Map<String, ?> values) {
        if (values == null || values.isEmpty()) return this;
        ApiResponseDto<T> result = this;
        for (Map.Entry<String, ?> entry : values.entrySet()) {
            result = result.withExtra(entry.getKey(), entry.getValue());
        }
        return result;
    }

    @JsonAnyGetter
    public Map<String, Object> additionalResponseProperties() {
        return extraProperties;
    }
}
