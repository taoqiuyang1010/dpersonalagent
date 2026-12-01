package com.deepersonal.deepersonal.server.identity.api;

import com.deepersonal.deepersonal.server.identity.domain.UserAccount;
import com.deepersonal.deepersonal.server.identity.domain.UserAccountRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Read-only profile for the authenticated non-admin client. */
@RestController
@RequestMapping("/api/v1/client")
public class ClientProfileController {

  private final UserAccountRepository users;

  /**
   * Creates the controller.
   *
   * @param users user repository
   */
  public ClientProfileController(UserAccountRepository users) {
    this.users = users;
  }

  /**
   * Returns the signed-in user's profile.
   *
   * @param jwt authenticated client token
   * @return profile identity and display name
   */
  @GetMapping("/me")
  public ClientProfile me(@AuthenticationPrincipal Jwt jwt) {
    UserAccount account = users.findById(jwt.getSubject())
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    return new ClientProfile(account.id(), account.login(), account.displayName(), account.orgId());
  }
}
