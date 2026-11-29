package com.deepersonal.deepersonal.server.directory.application;

/** Thrown when a role code does not exist in the organization. */
public class InvalidRoleException extends RuntimeException {

  /**
   * Creates the exception.
   *
   * @param code unknown role code
   */
  public InvalidRoleException(String code) {
    super("Unknown role: " + code);
  }
}
