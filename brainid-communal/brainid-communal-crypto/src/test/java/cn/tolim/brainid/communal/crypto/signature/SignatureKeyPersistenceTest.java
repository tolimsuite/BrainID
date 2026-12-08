package cn.tolim.brainid.communal.crypto.signature;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.crypto.totp.TotpEnrollment;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SignatureKeyPersistenceTest {

    @TempDir
    Path keyDirectory;

    @Test
    void reopensPersistedRsaAndTotpKeys() {
        Map<String, String> settings = Map.of(
                "spissatus.key.provider", "file",
                "spissatus.key.file.directory", keyDirectory.toString(),
                "spissatus.key.master.password", "test-master-password-123");

        byte[] data = "persisted-signature".getBytes(StandardCharsets.UTF_8);
        byte[] signature;
        String totpKeyId;
        String totpCode;
        RsaPublicKeyJwk jwk;

        try (CryptoFacade facade = CryptoFacade.create(settings)) {
            facade.signatures().ensureRsaKey("brainid-test-signing", 2048);
            signature = facade.signatures().sign("brainid-test-signing", data);
            jwk = facade.signatures().publicKeyJwk("brainid-test-signing");
            TotpEnrollment enrollment = facade.totp().importSecret(
                    "12345678901234567890123456789012".getBytes(StandardCharsets.US_ASCII));
            totpKeyId = enrollment.keyId();
            totpCode = facade.totp().generate(totpKeyId, Instant.ofEpochSecond(59));
        }

        try (CryptoFacade facade = CryptoFacade.create(settings)) {
            facade.signatures().ensureRsaKey("brainid-test-signing", 2048);

            assertThat(facade.signatures().verify("brainid-test-signing", data, signature)).isTrue();
            assertThat(facade.signatures().publicKeyJwk("brainid-test-signing")).isEqualTo(jwk);
            assertThat(facade.totp().generate(totpKeyId, Instant.ofEpochSecond(59))).isEqualTo(totpCode);
        }
    }
}