package cn.tolim.brainid.sso.radius;

import cn.tolim.brainid.communal.data.radius.RadiusClient;
import cn.tolim.brainid.communal.data.radius.RadiusSecretCipher;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RadiusClientSecretsTest {

    private static final String KEY = "radius-client-secret-key-for-tests";

    @Test
    void decryptsSecretsWrittenThroughTheManagementCipher() {
        byte[] plaintext = "shared-secret-value".getBytes(StandardCharsets.UTF_8);
        byte[] ciphertext = RadiusSecretCipher.encrypt(
                KEY.getBytes(StandardCharsets.UTF_8), "branch-vpn", plaintext);
        RadiusClientSecrets secrets = new RadiusClientSecrets(
                List.of(new RadiusClient("client-1", "inst-1", "branch-vpn", "10.0.0.0/8",
                        ciphertext, 1, Instant.parse("2026-01-01T00:00:00Z"))),
                new RadiusClientFilter(List.of("192.0.2.0/24")),
                "fallback-secret-value".getBytes(StandardCharsets.UTF_8),
                KEY);

        assertThat(secrets.secretFor("10.1.2.3")).hasValueSatisfying(
                secret -> assertThat(secret).containsExactly(plaintext));
    }
}