package com.deepersonal.deepersonal.server.identity.application;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** JWT signing and lifetime settings. */
@ConfigurationProperties(prefix = "security.jwt")
public class IdentityProperties {

  private String secret;
  private String issuer = "deepersonal";
  private Duration accessTtl = Duration.ofMinutes(15);
  private Duration refreshTtl = Duration.ofDays(30);

  /**
   * Fails startup when the signing secret cannot support HS256.
   */
  public void validate() {
    if (secret == null || secret.getBytes(java.nio.charset.StandardCharsets.UTF_8).length < 32) {
      throw new IllegalStateException("security.jwt.secret must be at least 32 bytes");
    }
    if (accessTtl.isNegative() || accessTtl.isZero()
        || refreshTtl.isNegative() || refreshTtl.isZero()) {
      throw new IllegalStateException("JWT lifetimes must be positive");
    }
  }

  public String getSecret() {
    return secret;
  }

  public void setSecret(String secret) {
    this.secret = secret;
  }

  public String getIssuer() {
    return issuer;
  }

  public void setIssuer(String issuer) {
    this.issuer = issuer;
  }

  public Duration getAccessTtl() {
    return accessTtl;
  }

  public void setAccessTtl(Duration accessTtl) {
    this.accessTtl = accessTtl;
  }

  public Duration getRefreshTtl() {
    return refreshTtl;
  }

  public void setRefreshTtl(Duration refreshTtl) {
    this.refreshTtl = refreshTtl;
  }
}
