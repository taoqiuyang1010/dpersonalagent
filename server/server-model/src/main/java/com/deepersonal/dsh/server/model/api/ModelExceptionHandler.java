package com.deepersonal.deepersonal.server.model.api;

import com.deepersonal.deepersonal.server.model.application.InvalidAccessRuleException;
import com.deepersonal.deepersonal.server.model.application.InvalidProviderKindException;
import com.deepersonal.deepersonal.server.model.application.ModelConflictException;
import com.deepersonal.deepersonal.server.model.application.ModelNotFoundException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Maps model-management failures to problem details. */
@RestControllerAdvice
public class ModelExceptionHandler {

  /**
   * Maps missing providers or models to 404.
   *
   * @param error failure
   * @return problem detail
   */
  @ExceptionHandler(ModelNotFoundException.class)
  public ProblemDetail notFound(ModelNotFoundException error) {
    ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, error.getMessage());
    detail.setTitle("Not Found");
    detail.setProperty("code", "model_not_found");
    return detail;
  }

  /**
   * Maps an unsupported provider kind to 400.
   *
   * @param error failure
   * @return problem detail
   */
  @ExceptionHandler(InvalidProviderKindException.class)
  public ProblemDetail invalidKind(InvalidProviderKindException error) {
    ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, error.getMessage());
    detail.setTitle("Bad Request");
    detail.setProperty("code", "model_provider_kind_invalid");
    return detail;
  }

  /**
   * Maps an invalid access rule to 400.
   *
   * @param error failure
   * @return problem detail
   */
  @ExceptionHandler(InvalidAccessRuleException.class)
  public ProblemDetail invalidRule(InvalidAccessRuleException error) {
    ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, error.getMessage());
    detail.setTitle("Bad Request");
    detail.setProperty("code", "model_access_rule_invalid");
    return detail;
  }

  /**
   * Maps duplicate provider or model names to 409.
   *
   * @param error failure
   * @return problem detail
   */
  @ExceptionHandler({ModelConflictException.class, DataIntegrityViolationException.class})
  public ProblemDetail conflict(RuntimeException error) {
    ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Name already exists");
    detail.setTitle("Conflict");
    detail.setProperty("code", "model_conflict");
    return detail;
  }
}
