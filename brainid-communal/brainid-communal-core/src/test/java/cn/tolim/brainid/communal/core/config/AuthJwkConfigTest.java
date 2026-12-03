package cn.tolim.brainid.communal.core.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuthJwkConfigTest {

    @Test
    void missingJwtSecretFailsFast() {
        AuthJwkConfig config = new AuthJwkConfig();
        config.setRefreshSecret("test-refresh-secret-at-least-32-characters");

        assertThatThrownBy(config::checkProductionEnvironmentSecret)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("brainid.auth.jwt.secret");
    }

    @Test
    void missingRefreshSecretFailsFast() {
        AuthJwkConfig config = new AuthJwkConfig();
        config.setSecret("test-jwt-secret-that-is-at-least-32-characters");

        assertThatThrownBy(config::checkProductionEnvironmentSecret)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("brainid.auth.jwt.refresh.secret");
    }

    @Test
    void toStringDoesNotExposeSecrets() {
        AuthJwkConfig config = new AuthJwkConfig();
        config.setSecret("test-jwt-secret-that-is-at-least-32-characters");
        config.setRefreshSecret("test-refresh-secret-at-least-32-characters");

        assertThat(config.toString())
                .doesNotContain(config.getSecret())
                .doesNotContain(config.getRefreshSecret());
    }
}
