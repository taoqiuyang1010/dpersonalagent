package com.deepersonal.deepersonal.server.directory.api;

import com.deepersonal.deepersonal.server.directory.application.DuplicateLoginException;
import com.deepersonal.deepersonal.server.directory.application.InvalidRoleException;
import com.deepersonal.deepersonal.server.directory.application.UserNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Maps directory failures to problem details. */
@RestControllerAdvice
public class DirectoryExceptionHandler {

  /**
   * Maps an existing login to 409.
   *
   * @param error failure
   * @return problem detail
   */
  @ExceptionHandler(DuplicateLoginException.class)
  public ProblemDetail duplicateLogin(DuplicateLoginException error) {
    ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, error.getMessage());
    detail.setTitle("Conflict");
    detail.setProperty("code", "directory_login_exists");
    return detail;
  }

  /**
   * Maps an unknown role to 400.
   *
   * @param error failure
   * @return problem detail
   */
  @ExceptionHandler(InvalidRoleException.class)
  public ProblemDetail invalidRole(InvalidRoleException error) {
    ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, error.getMessage());
    detail.setTitle("Bad Request");
    detail.setProperty("code", "directory_role_unknown");
    return detail;
  }

  /**
   * Maps a missing user to 404.
   *
   * @param error failure
   * @return problem detail
   */
  @ExceptionHandler(UserNotFoundException.class)
  public ProblemDetail userNotFound(UserNotFoundException error) {
    ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, error.getMessage());
    detail.setTitle("Not Found");
    detail.setProperty("code", "directory_user_not_found");
    return detail;
  }
}
