package com.deepersonal.deepersonal.server.model.application;

/** Thrown when a provider kind is not supported. */
public class InvalidProviderKindException extends RuntimeException {

  /**
   * Creates the exception.
   *
   * @param kind unsupported kind
   */
  public InvalidProviderKindException(String kind) {
    super("Unsupported provider kind: " + kind);
  }
}
