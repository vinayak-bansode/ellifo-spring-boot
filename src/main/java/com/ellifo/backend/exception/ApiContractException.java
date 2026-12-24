package com.ellifo.backend.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/** An API failure with the stable code and details consumed by Flutter clients. */
public class ApiContractException extends RuntimeException {
  private final HttpStatus status;
  private final String code;
  private final Map<String, Object> data;

  public ApiContractException(
      HttpStatus status, String code, String message, Map<String, Object> data) {
    super(message);
    this.status = status;
    this.code = code;
    this.data = data == null ? Map.of() : Map.copyOf(data);
  }

  public HttpStatus status() { return status; }
  public String code() { return code; }
  public Map<String, Object> data() { return data; }
}
