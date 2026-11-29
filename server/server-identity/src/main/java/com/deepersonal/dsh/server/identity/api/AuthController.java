package com.deepersonal.deepersonal.server.identity.api;

import com.deepersonal.deepersonal.server.identity.application.AuthService;
import com.deepersonal.deepersonal.server.identity.application.TokenPair;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Local login, refresh, and logout endpoints. */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

  private final AuthService authService;

  /**
   * Creates the controller.
   *
   * @param authService authentication service
   */
  public AuthController(AuthService authService) {
    this.authService = authService;
  }

  /**
   * Authenticates a user and returns a token pair.
   *
   * @param request login payload
   * @return token pair
   */
  @PostMapping("/login")
  public TokenPair login(@Valid @RequestBody LoginRequest request) {
    return authService.login(request.login(), request.password(), request.deviceName());
  }

  /**
   * Rotates a refresh token.
   *
   * @param request refresh payload
   * @return new token pair
   */
  @PostMapping("/refresh")
  public TokenPair refresh(@Valid @RequestBody RefreshRequest request) {
    return authService.refresh(request.refreshToken());
  }

  /**
   * Revokes a refresh token.
   *
   * @param request logout payload
   */
  @PostMapping("/logout")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void logout(@Valid @RequestBody LogoutRequest request) {
    authService.logout(request.refreshToken());
  }
}
