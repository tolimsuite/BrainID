package cn.tolim.brainid.application.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class ClientTest {

    private static final String SECRET_HASH = "argon2id$19$65536:3:1$c2FsdA$aGFzaA";

    @Test
    void copiesListsImmutably() {
        List<String> redirectUris = new ArrayList<>(List.of("https://portal.example.com/callback"));
        Client client = client(redirectUris);

        redirectUris.add("https://redirected.example.com/callback");

        assertThat(client.redirectUris()).containsExactly("https://portal.example.com/callback");
        assertThatThrownBy(() -> client.scopes().add("admin"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void keepsSecretHashOutOfToString() {
        Client client = client(List.of("https://portal.example.com/callback"));

        assertThat(client.toString())
                .doesNotContain(SECRET_HASH)
                .contains("portal-client");
    }

    private static Client client(List<String> redirectUris) {
        return new Client(
                42L,
                "portal-client",
                SECRET_HASH,
                "Portal",
                redirectUris,
                List.of("authorization_code"),
                List.of("openid"),
                List.of("/api/reports"),
                List.of("10.0.0.0/8"),
                900,
                86_400,
                ClientStatus.ACTIVE,
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-01-01T00:00:00Z"),
                0);
    }
}