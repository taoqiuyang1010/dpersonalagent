package com.deepersonal.deepersonal.server.model.application;

/** Thrown when a provider or model does not exist. */
public class ModelNotFoundException extends RuntimeException {

  /**
   * Creates the exception.
   *
   * @param message safe message
   */
  public ModelNotFoundException(String message) {
    super(message);
  }
}
