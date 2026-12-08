package cn.tolim.brainid.core.token.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.time.Duration;

import org.junit.jupiter.api.Test;

class TokenPropertiesTest {

    private static final String SECRET_KEY = "synthetic-token-module-hs256-secret";

    @Test
    void rejectsBlankSecretKey() {
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> new TokenProperties(" ", "login", Duration.ofMinutes(15)))
                .withMessage("brainid.token.jwt.secret-key must not be blank");
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> new TokenProperties(null, "login", Duration.ofMinutes(15)))
                .withMessage("brainid.token.jwt.secret-key must not be blank");
    }

    @Test
    void rejectsBlankLoginType() {
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> new TokenProperties(SECRET_KEY, "", Duration.ofMinutes(15)))
                .withMessage("brainid.token.jwt.login-type must not be blank");
    }

    @Test
    void rejectsAccessTokenTtlShorterThanOneSecond() {
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> new TokenProperties(SECRET_KEY, "login", Duration.ZERO))
                .withMessageContaining("brainid.token.jwt.access-token-ttl must be at least one second");
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> new TokenProperties(SECRET_KEY, "login", Duration.ofMillis(500)))
                .withMessageContaining("brainid.token.jwt.access-token-ttl must be at least one second");
    }

    @Test
    void keepsValidatedValues() {
        TokenProperties properties = new TokenProperties(SECRET_KEY, "resource-server", Duration.ofMinutes(30));

        assertThat(properties.secretKey()).isEqualTo(SECRET_KEY);
        assertThat(properties.loginType()).isEqualTo("resource-server");
        assertThat(properties.accessTokenTtl()).isEqualTo(Duration.ofMinutes(30));
    }
}