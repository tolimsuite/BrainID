package cn.tolim.brainid.communal.authentication.provider.passkey.config;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PasskeyPropertiesTest {

    @Test
    void isDisabledAndDoesNotTrustLocalhostByDefault() {
        PasskeyProperties properties = new PasskeyProperties();

        assertThat(properties.isEnabled()).isFalse();
        assertThat(properties.getRelyingParty().getId()).isNull();
        assertThat(properties.getRelyingParty().getAllowedOrigins()).isEmpty();
        assertThatCode(properties::validateConfiguration).doesNotThrowAnyException();
    }

    @Test
    void enabledPasskeyRequiresExplicitRelyingPartyAndOrigins() {
        PasskeyProperties properties = new PasskeyProperties();
        properties.setEnabled(true);

        assertThatThrownBy(properties::validateConfiguration)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PASSKEY_RP_ID");

        properties.getRelyingParty().setId("oauth.example.test");
        assertThatThrownBy(properties::validateConfiguration)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PASSKEY_ALLOWED_ORIGINS");

        properties.getRelyingParty().setAllowedOrigins(List.of("https://oauth.example.test"));
        assertThatCode(properties::validateConfiguration).doesNotThrowAnyException();
    }
}
