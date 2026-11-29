package com.deepersonal.deepersonal.server.identity.application;

import com.deepersonal.deepersonal.server.identity.domain.UserAccount;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;

/** Issues and decodes HS256 access tokens. */
@Service
public class JwtTokenService {

  private final IdentityProperties properties;
  private final NimbusJwtEncoder encoder;
  private final NimbusJwtDecoder decoder;

  /**
   * Creates the service and validates the signing secret.
   *
   * @param properties JWT settings
   */
  public JwtTokenService(IdentityProperties properties) {
    properties.validate();
    SecretKey key = new SecretKeySpec(
        properties.getSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    this.properties = properties;
    this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
    this.decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
  }

  /**
   * Issues a signed access token for one user.
   *
   * @param user authenticated user
   * @param roles role codes granted to the user
   * @return compact JWT
   */
  public String issueAccessToken(UserAccount user, java.util.List<String> roles) {
    Instant now = Instant.now();
    JwtClaimsSet claims = JwtClaimsSet.builder()
        .issuer(properties.getIssuer())
        .subject(user.id())
        .issuedAt(now)
        .expiresAt(now.plus(properties.getAccessTtl()))
        .claim("org_id", user.orgId())
        .claim("login", user.login())
        .claim("roles", roles)
        .build();
    JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
    return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
  }

  /**
   * Decodes and validates an access token.
   *
   * @param token compact JWT
   * @return decoded token
   */
  public Jwt decode(String token) {
    return decoder.decode(token);
  }

  /**
   * Returns the decoder used by the resource-server filter chain.
   *
   * @return JWT decoder
   */
  public JwtDecoder decoder() {
    return decoder;
  }
}
