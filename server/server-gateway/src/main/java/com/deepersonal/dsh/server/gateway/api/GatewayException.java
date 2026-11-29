package com.deepersonal.deepersonal.server.gateway.api;

import org.springframework.http.HttpStatus;

/** A gateway failure raised before the SSE stream starts. */
public class GatewayException extends RuntimeException {

  private final HttpStatus status;
  private final String code;

  /**
   * Creates the failure.
   *
   * @param status HTTP status
   * @param code stable code
   * @param message safe message
   */
  public GatewayException(HttpStatus status, String code, String message) {
    super(message);
    this.status = status;
    this.code = code;
  }

  public HttpStatus status() {
    return status;
  }

  public String code() {
    return code;
  }
}
