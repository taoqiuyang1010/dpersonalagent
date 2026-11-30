package com.deepersonal.deepersonal.server.identity.domain;

import java.util.List;
import java.util.Optional;

/** Reads user accounts for authentication. */
public interface UserAccountRepository {

  /**
   * Finds a user by login name.
   *
   * @param login login name
   * @return the account, or empty when absent
   */
  Optional<UserAccount> findByLogin(String login);

  /**
   * Finds a user by id.
   *
   * @param id user id
   * @return the account, or empty when absent
   */
  Optional<UserAccount> findById(String id);

  /**
   * Lists role codes assigned to a user.
   *
   * @param userId user id
   * @return role codes ordered by code
   */
  List<String> findRoleCodes(String userId);
}
