package com.deepersonal.deepersonal.server.identity.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.deepersonal.deepersonal.server.identity.domain.UserAccount;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

class JwtTokenServiceTest {

  @Test
  void issuesAndDecodesAccessToken() {
    IdentityProperties properties = new IdentityProperties();
    properties.setSecret("01234567890123456789012345678901");
    properties.setIssuer("deepersonal-test");
    JwtTokenService service = new JwtTokenService(properties);
    UserAccount user = new UserAccount("u1", "o1", "alice", "Alice", "ACTIVE", "hash");

    Jwt jwt = service.decode(service.issueAccessToken(user, java.util.List.of("ADMIN")));

    assertEquals("u1", jwt.getSubject());
    assertEquals("o1", jwt.getClaim("org_id"));
    assertEquals("alice", jwt.getClaim("login"));
    assertEquals("deepersonal-test", jwt.getClaim("iss"));
    assertNotNull(jwt.getExpiresAt());
  }
}
