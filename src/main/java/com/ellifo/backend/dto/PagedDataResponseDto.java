package com.ellifo.backend.dto;

import java.util.List;

/** Keeps the existing page metadata and item keys under the API envelope's data field. */
public record PagedDataResponseDto<T>(
    long total, int page, int limit, int totalPages, List<T> data) {}
