package cn.tolim.brainid.core.configuration;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class PasswordConfigurationTest {

  private final PasswordEncoder passwordEncoder = new PasswordConfiguration().passwordEncoder();

  @Test
  void encodesNewPasswordsWithArgon2() {
    String encoded = passwordEncoder.encode("S3cret-passphrase");

    assertThat(encoded).startsWith("{argon2}");
    assertThat(passwordEncoder.matches("S3cret-passphrase", encoded)).isTrue();
  }

  @Test
  void stillMatchesLegacyBcryptHashes() {
    String legacy = "{bcrypt}" + new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder()
        .encode("Legacy-passphrase");

    assertThat(passwordEncoder.matches("Legacy-passphrase", legacy)).isTrue();
  }
}
