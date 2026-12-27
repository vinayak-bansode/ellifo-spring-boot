package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.exception.ApiContractException;
import jakarta.validation.ConstraintViolationException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.server.ResponseStatusException;

/** Logs request failures with their stack trace and returns the API's standard response envelope. */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

  @ExceptionHandler(ApiContractException.class)
  public ResponseEntity<java.util.Map<String, Object>> apiContract(ApiContractException exception) {
    java.util.Map<String, Object> body = new java.util.LinkedHashMap<>();
    body.put("success", false);
    body.put("message", exception.getMessage());
    if (exception.code() != null) body.put("code", exception.code());
    if (!exception.data().isEmpty()) body.put("data", exception.data());
    return ResponseEntity.status(exception.status()).body(body);
  }

  @ExceptionHandler(ResponseStatusException.class)
  public ResponseEntity<ApiResponseDto<Void>> responseStatus(ResponseStatusException exception) {
    HttpStatus status = HttpStatus.valueOf(exception.getStatusCode().value());
    log.warn("Request failed with HTTP {}: {}", status.value(), exception.getReason(), exception);
    return ResponseEntity.status(status)
        .body(new ApiResponseDto<>(false, exception.getReason(), null));
  }

  @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
  public ResponseEntity<ApiResponseDto<Void>> invalidRequest(Exception exception) {
    String message;
    if (exception instanceof MethodArgumentNotValidException invalid) {
      message = invalid.getBindingResult().getFieldErrors().stream()
          .map(error -> error.getField() + ": " + error.getDefaultMessage())
          .collect(Collectors.joining("; "));
    } else {
      BindException invalid = (BindException) exception;
      message = invalid.getBindingResult().getFieldErrors().stream()
          .map(error -> error.getField() + ": " + error.getDefaultMessage())
          .collect(Collectors.joining("; "));
    }
    log.warn("Request validation failed: {}", message, exception);
    return ResponseEntity.badRequest().body(new ApiResponseDto<>(false, message, null));
  }

  @ExceptionHandler(ConstraintViolationException.class)
  public ResponseEntity<ApiResponseDto<Void>> constraintViolation(
      ConstraintViolationException exception) {
    log.warn("Request constraint failed", exception);
    return ResponseEntity.badRequest()
        .body(new ApiResponseDto<>(false, exception.getMessage(), null));
  }

  @ExceptionHandler({
    HttpMessageNotReadableException.class,
    MissingServletRequestParameterException.class,
    MethodArgumentTypeMismatchException.class
  })
  public ResponseEntity<ApiResponseDto<Void>> unreadableRequest(Exception exception) {
    log.warn("Request could not be bound", exception);
    return ResponseEntity.badRequest()
        .body(new ApiResponseDto<>(false, "Request parameters or body are invalid", null));
  }

  @ExceptionHandler(NoResourceFoundException.class)
  public ResponseEntity<ApiResponseDto<Void>> resourceNotFound(
      NoResourceFoundException exception) {
    log.warn("Request path was not found: {}", exception.getResourcePath());
    return ResponseEntity.status(HttpStatus.NOT_FOUND)
        .body(new ApiResponseDto<>(false, "Requested endpoint was not found", null));
  }

  @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
  public ResponseEntity<ApiResponseDto<Void>> mediaTypeNotAcceptable(
      HttpMediaTypeNotAcceptableException exception, HttpServletRequest request) {
    if (Boolean.TRUE.equals(request.getAttribute(
        com.ellifo.backend.config.ApiPrefixFilter.API_PREFIX_REQUEST_ATTRIBUTE))) {
      return ResponseEntity.status(HttpStatus.NOT_FOUND)
          .body(new ApiResponseDto<>(false, "Requested API endpoint was not found", null));
    }
    return ResponseEntity.status(HttpStatus.NOT_ACCEPTABLE)
        .body(new ApiResponseDto<>(false, "Requested response format is not supported", null));
  }

  @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
  public ResponseEntity<ApiResponseDto<Void>> methodNotAllowed(
      HttpRequestMethodNotSupportedException exception) {
    return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
        .body(new ApiResponseDto<>(false, "HTTP method is not supported for this endpoint", null));
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<ApiResponseDto<Void>> dataConflict(
      DataIntegrityViolationException exception) {
    log.warn("Request conflicted with stored data", exception);
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(new ApiResponseDto<>(false, "The requested change conflicts with existing data", null));
  }

  @ExceptionHandler(AccessDeniedException.class)
  public ResponseEntity<ApiResponseDto<Void>> accessDenied(AccessDeniedException exception) {
    log.warn("Access denied: {}", exception.getMessage(), exception);
    return ResponseEntity.status(HttpStatus.FORBIDDEN)
        .body(new ApiResponseDto<>(false, exception.getMessage(), null));
  }

  @ExceptionHandler(AuthenticationException.class)
  public ResponseEntity<ApiResponseDto<Void>> authenticationRequired(
      AuthenticationException exception) {
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
        .body(new ApiResponseDto<>(false, "Authentication is required", null));
  }

  @ExceptionHandler(IllegalArgumentException.class)
  public ResponseEntity<ApiResponseDto<Void>> illegalArgument(IllegalArgumentException exception) {
    log.warn("Invalid request: {}", exception.getMessage(), exception);
    return ResponseEntity.badRequest()
        .body(new ApiResponseDto<>(false, exception.getMessage(), null));
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ApiResponseDto<Void>> unexpected(Exception exception) {
    log.error("Unhandled request failure", exception);
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
        .body(new ApiResponseDto<>(false, "Internal server error", null));
  }
}
