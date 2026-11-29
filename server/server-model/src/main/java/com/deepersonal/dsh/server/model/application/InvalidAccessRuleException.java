package com.deepersonal.deepersonal.server.model.application;

/** Thrown when an access rule request is invalid. */
public class InvalidAccessRuleException extends RuntimeException {

  /**
   * Creates the exception.
   *
   * @param message safe message
   */
  public InvalidAccessRuleException(String message) {
    super(message);
  }
}
