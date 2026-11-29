package com.deepersonal.deepersonal.server.model.application;

/** Thrown when a provider or model name already exists. */
public class ModelConflictException extends RuntimeException {

  /**
   * Creates the exception.
   *
   * @param message safe message
   */
  public ModelConflictException(String message) {
    super(message);
  }
}
