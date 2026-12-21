package com.ellifo.backend.dto;

public record ApiResponseDto<T>(boolean success, String message, T data) {
    public static <T> ApiResponseDto<T> success(String message, T data) {
        return new ApiResponseDto<>(true, message, data);
    }

    public static <T> ApiResponseDto<T> success(T data) {
        return new ApiResponseDto<>(true, null, data);
    }
}
