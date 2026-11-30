package com.deepersonal.deepersonal.server.directory.application;

/** Thrown when a login already exists in the organization. */
public class DuplicateLoginException extends RuntimeException {

  /** Creates the exception. */
  public DuplicateLoginException() {
    super("Login already exists");
  }
}
