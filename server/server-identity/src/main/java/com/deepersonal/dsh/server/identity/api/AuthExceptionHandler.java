package com.deepersonal.deepersonal.server.identity.api;

import com.deepersonal.deepersonal.server.identity.application.InvalidCredentialsException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Maps authentication failures to problem details without leaking account state. */
@RestControllerAdvice
public class AuthExceptionHandler {

  /**
   * Maps invalid credentials to 401.
   *
   * @param error thrown failure
   * @return problem detail
   */
  @ExceptionHandler(InvalidCredentialsException.class)
  public ProblemDetail invalidCredentials(InvalidCredentialsException error) {
    ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, error.getMessage());
    detail.setTitle("Unauthorized");
    detail.setProperty("code", "auth_invalid");
    return detail;
  }

  /**
   * Maps request validation failures to 400.
   *
   * @param error validation failure
   * @return problem detail
   */
  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ProblemDetail invalidRequest(MethodArgumentNotValidException error) {
    ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Invalid request");
    detail.setTitle("Bad Request");
    detail.setProperty("code", "request_invalid");
    return detail;
  }
}
