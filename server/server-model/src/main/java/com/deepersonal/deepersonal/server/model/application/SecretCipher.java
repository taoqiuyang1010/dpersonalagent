package com.deepersonal.deepersonal.server.model.application;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** AES-256-GCM encryption for provider API keys. */
@Service
public class SecretCipher {

  private static final int IV_BYTES = 12;
  private static final int TAG_BITS = 128;

  private final SecretKeySpec key;
  private final SecureRandom random = new SecureRandom();

  /**
   * Creates the cipher from a base64-encoded key.
   *
   * @param encodedKey base64 key material, at least 32 bytes
   */
  public SecretCipher(@Value("${model.secret-key}") String encodedKey) {
    byte[] bytes = Base64.getDecoder().decode(encodedKey);
    if (bytes.length < 32) {
      throw new IllegalStateException("model.secret-key must decode to at least 32 bytes");
    }
    this.key = new SecretKeySpec(Arrays.copyOf(bytes, 32), "AES");
  }

  /**
   * Encrypts one UTF-8 value.
   *
   * @param plaintext value to encrypt
   * @return base64 of IV and ciphertext
   */
  public String encrypt(String plaintext) {
    try {
      byte[] iv = new byte[IV_BYTES];
      random.nextBytes(iv);
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
      byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
      byte[] payload = new byte[iv.length + ciphertext.length];
      System.arraycopy(iv, 0, payload, 0, iv.length);
      System.arraycopy(ciphertext, 0, payload, iv.length, ciphertext.length);
      return Base64.getEncoder().encodeToString(payload);
    } catch (Exception error) {
      throw new IllegalStateException("Unable to encrypt provider secret", error);
    }
  }

  /**
   * Decrypts one stored value.
   *
   * @param encoded base64 of IV and ciphertext
   * @return UTF-8 plaintext
   */
  public String decrypt(String encoded) {
    try {
      byte[] payload = Base64.getDecoder().decode(encoded);
      byte[] iv = Arrays.copyOfRange(payload, 0, IV_BYTES);
      byte[] ciphertext = Arrays.copyOfRange(payload, IV_BYTES, payload.length);
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
      return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
    } catch (Exception error) {
      throw new IllegalStateException("Unable to decrypt provider secret", error);
    }
  }
}
