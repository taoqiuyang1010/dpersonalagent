package com.deepersonal.deepersonal.server.gateway.api;

import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Maps pre-stream gateway failures to problem details. */
@RestControllerAdvice
public class GatewayExceptionHandler {

  /**
   * Maps a gateway failure to its status.
   *
   * @param error failure
   * @return problem detail
   */
  @ExceptionHandler(GatewayException.class)
  public ProblemDetail gateway(GatewayException error) {
    ProblemDetail detail = ProblemDetail.forStatusAndDetail(error.status(), error.getMessage());
    detail.setTitle(error.status().getReasonPhrase());
    detail.setProperty("code", error.code());
    return detail;
  }
}
