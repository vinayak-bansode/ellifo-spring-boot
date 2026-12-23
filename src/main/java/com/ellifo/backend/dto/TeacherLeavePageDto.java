package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record TeacherLeavePageDto(Long total, Integer page, Integer limit, Integer totalPages) {}
