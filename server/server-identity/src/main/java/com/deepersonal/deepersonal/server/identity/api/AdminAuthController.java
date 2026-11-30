package com.deepersonal.deepersonal.server.identity.api;

import com.deepersonal.deepersonal.server.identity.application.AuthService;
import com.deepersonal.deepersonal.server.identity.application.IdentityProperties;
import com.deepersonal.deepersonal.server.identity.application.InvalidCredentialsException;
import com.deepersonal.deepersonal.server.identity.application.JwtTokenService;
import com.deepersonal.deepersonal.server.identity.application.TokenPair;
import jakarta.validation.Valid;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletResponse;

/** Browser-facing admin authentication backed by the Java auth service. */
@RestController
@RequestMapping("/api/admin/auth")
public class AdminAuthController {

  private static final String REFRESH_COOKIE = "deepersonal_admin_refresh";
  private static final String REFRESH_PATH = "/api/admin/auth";

  private final AuthService authService;
  private final JwtTokenService jwtTokenService;
  private final IdentityProperties properties;
  private final boolean secureCookie;

  /**
   * Creates the controller.
   *
   * @param authService authentication service
   * @param jwtTokenService token decoder
   * @param properties JWT settings
   * @param secureCookie whether the refresh cookie requires HTTPS
   */
  public AdminAuthController(
      AuthService authService,
      JwtTokenService jwtTokenService,
      IdentityProperties properties,
      @Value("${security.admin.cookie-secure:false}") boolean secureCookie) {
    this.authService = authService;
    this.jwtTokenService = jwtTokenService;
    this.properties = properties;
    this.secureCookie = secureCookie;
  }

  /**
   * Authenticates an administrator and returns a short-lived access token.
   *
   * @param request login payload
   * @param response servlet response that receives the refresh cookie
   * @return access token and user
   */
  @PostMapping("/login")
  public AdminTokenResponse login(
      @Valid @RequestBody LoginRequest request,
      HttpServletResponse response) {
    TokenPair pair = authService.login(request.login(), request.password(), "admin-web");
    setRefreshCookie(response, pair.refreshToken());
    return toResponse(pair);
  }

  /**
   * Rotates the refresh cookie and returns a new access token.
   *
   * @param refreshToken refresh cookie value
   * @param response servlet response that receives the rotated cookie
   * @return access token and user
   */
  @PostMapping("/refresh")
  public AdminTokenResponse refresh(
      @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken,
      HttpServletResponse response) {
    if (refreshToken == null || refreshToken.isBlank()) {
      throw new InvalidCredentialsException();
    }
    TokenPair pair = authService.refresh(refreshToken);
    setRefreshCookie(response, pair.refreshToken());
    return toResponse(pair);
  }

  /**
   * Revokes the refresh token and clears the cookie.
   *
   * @param refreshToken refresh cookie value
   * @param response servlet response that clears the cookie
   */
  @PostMapping("/logout")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void logout(
      @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken,
      HttpServletResponse response) {
    if (refreshToken != null && !refreshToken.isBlank()) {
      authService.logout(refreshToken);
    }
    clearRefreshCookie(response);
  }

  /**
   * Returns the authenticated administrator from the access token.
   *
   * @param jwt authenticated token
   * @return administrator identity
   */
  @GetMapping("/session")
  public AdminUser session(@AuthenticationPrincipal Jwt jwt) {
    if (jwt == null) {
      throw new InvalidCredentialsException();
    }
    return new AdminUser(
        jwt.getSubject(),
        jwt.getClaimAsString("login"),
        jwt.getClaimAsString("org_id"));
  }

  private AdminTokenResponse toResponse(TokenPair pair) {
    Jwt jwt = jwtTokenService.decode(pair.accessToken());
    AdminUser user = new AdminUser(
        jwt.getSubject(),
        jwt.getClaimAsString("login"),
        jwt.getClaimAsString("org_id"));
    return new AdminTokenResponse(pair.accessToken(), pair.expiresIn(), user);
  }

  private void setRefreshCookie(HttpServletResponse response, String refreshToken) {
    ResponseCookie cookie = ResponseCookie.from(REFRESH_COOKIE, refreshToken)
        .httpOnly(true)
        .secure(secureCookie)
        .sameSite("Strict")
        .path(REFRESH_PATH)
        .maxAge(Duration.ofDays(30))
        .build();
    response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
  }

  private void clearRefreshCookie(HttpServletResponse response) {
    ResponseCookie cookie = ResponseCookie.from(REFRESH_COOKIE, "")
        .httpOnly(true)
        .secure(secureCookie)
        .sameSite("Strict")
        .path(REFRESH_PATH)
        .maxAge(Duration.ZERO)
        .build();
    response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
  }
}
