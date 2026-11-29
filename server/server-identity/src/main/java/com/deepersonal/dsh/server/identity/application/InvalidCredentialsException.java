package com.deepersonal.deepersonal.server.identity.application;

/** Thrown when a login or refresh attempt is not valid. */
public class InvalidCredentialsException extends RuntimeException {

  /** Creates the exception with a fixed safe message. */
  public InvalidCredentialsException() {
    super("Invalid credentials or refresh token");
  }
}
