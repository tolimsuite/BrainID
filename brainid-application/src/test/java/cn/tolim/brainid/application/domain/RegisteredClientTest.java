package cn.tolim.brainid.application.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

class RegisteredClientTest {

    @Test
    void keepsRawSecretOutOfToString() {
        Client client = new Client(
                42L,
                "portal-client",
                "argon2id$19$65536:3:1$c2FsdA$aGFzaA",
                "Portal",
                List.of("https://portal.example.com/callback"),
                List.of("authorization_code"),
                List.of("openid"),
                List.of(),
                List.of(),
                900,
                null,
                ClientStatus.ACTIVE,
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-01-01T00:00:00Z"),
                0);
        RegisteredClient registered = new RegisteredClient(client, "synthetic-raw-secret");

        assertThat(registered.toString())
                .doesNotContain("synthetic-raw-secret")
                .contains("portal-client");
    }
}