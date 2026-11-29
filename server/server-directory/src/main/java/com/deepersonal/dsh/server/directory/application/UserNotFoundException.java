package com.deepersonal.deepersonal.server.directory.application;

/** Thrown when a requested user does not exist. */
public class UserNotFoundException extends RuntimeException {

  /** Creates the exception. */
  public UserNotFoundException() {
    super("User not found");
  }
}
