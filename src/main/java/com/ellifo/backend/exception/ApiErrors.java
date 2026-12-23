package com.ellifo.backend.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Shared HTTP error factories used by services for domain and resource failures. */
public final class ApiErrors {
  private ApiErrors() {}

  public static ResponseStatusException badRequest(String message) {
    return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
  }

  public static ResponseStatusException badRequestException(String message) {
    return badRequest(message);
  }

  public static ResponseStatusException notFound(String message) {
    return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
  }

  public static ResponseStatusException notFoundException(String message) {
    return notFound(message);
  }
}
