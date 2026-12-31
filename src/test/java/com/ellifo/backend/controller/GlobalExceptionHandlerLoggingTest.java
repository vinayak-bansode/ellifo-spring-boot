package com.ellifo.backend.controller;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

class GlobalExceptionHandlerLoggingTest {
  private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
  private final Logger logger = (Logger) LoggerFactory.getLogger(GlobalExceptionHandler.class);
  private final ListAppender<ILoggingEvent> logs = new ListAppender<>();
  private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/users/42/signature");

  @BeforeEach
  void attachLogs() {
    logs.start();
    logger.addAppender(logs);
  }

  @AfterEach
  void detachLogs() {
    logger.detachAppender(logs);
    logs.stop();
  }

  @Test
  void missingSignatureProducesOneReadableLineWithoutStackTrace() {
    var response = handler.responseStatus(
        new ResponseStatusException(HttpStatus.NOT_FOUND, "Signature image not found"), request);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(logs.list).hasSize(1);
    assertThat(logs.list.get(0).getFormattedMessage())
        .isEqualTo("HTTP 404 | GET /users/42/signature | Signature image not found");
    assertThat(logs.list.get(0).getThrowableProxy()).isNull();
  }

  @Test
  void explicitServerFailureKeepsStackTraceAndCause() {
    handler.responseStatus(new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
        "Could not load signature", new IllegalStateException("Storage unavailable")), request);
    assertThat(logs.list).hasSize(1);
    assertThat(logs.list.get(0).getThrowableProxy()).isNotNull();
    assertThat(logs.list.get(0).getThrowableProxy().getCause().getMessage())
        .isEqualTo("Storage unavailable");
  }

  @Test
  void unexpectedFailureKeepsStackTraceAndRequestContext() {
    var response = handler.unexpected(new IllegalStateException("Storage unavailable"), request);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    assertThat(logs.list).hasSize(1);
    assertThat(logs.list.get(0).getFormattedMessage())
        .contains("HTTP 500", "GET /users/42/signature", "IllegalStateException");
    assertThat(logs.list.get(0).getThrowableProxy().getMessage()).isEqualTo("Storage unavailable");
  }
}
