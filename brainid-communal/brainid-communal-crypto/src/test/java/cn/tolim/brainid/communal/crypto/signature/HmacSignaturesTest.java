package cn.tolim.brainid.communal.crypto.signature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.nio.charset.StandardCharsets;

import cn.tolim.brainid.communal.crypto.error.CryptoException;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HmacSignaturesTest {

    private CryptoFacade facade;

    private String keyId;

    @BeforeEach
    void setUp() {
        facade = CryptoFacade.create();
        keyId = facade.hmacSignatures().createKey();
    }

    @AfterEach
    void tearDown() {
        facade.close();
    }

    @Test
    void createsKeyWithOpaqueIdentifier() {
        assertThat(keyId).isNotBlank();
        assertThat(facade.hmacSignatures().createKey()).isNotEqualTo(keyId);
    }

    @Test
    void signsAndVerifiesData() {
        byte[] data = "session-ticket".getBytes(StandardCharsets.UTF_8);

        byte[] signature = facade.hmacSignatures().sign(keyId, data);

        assertThat(signature).hasSize(32);
        assertThat(facade.hmacSignatures().verify(keyId, data, signature)).isTrue();
    }

    @Test
    void rejectsTamperedSignatureAndData() {
        byte[] data = "session-ticket".getBytes(StandardCharsets.UTF_8);
        byte[] signature = facade.hmacSignatures().sign(keyId, data);
        byte[] tamperedSignature = signature.clone();
        tamperedSignature[0] ^= 0x01;

        assertThat(facade.hmacSignatures().verify(keyId, data, tamperedSignature)).isFalse();
        assertThat(facade.hmacSignatures().verify(keyId, "other-ticket".getBytes(StandardCharsets.UTF_8), signature))
                .isFalse();
    }

    @Test
    void rejectsSignatureFromAnotherKey() {
        String otherKey = facade.hmacSignatures().createKey();
        byte[] data = "session-ticket".getBytes(StandardCharsets.UTF_8);
        byte[] signature = facade.hmacSignatures().sign(otherKey, data);

        assertThat(facade.hmacSignatures().verify(keyId, data, signature)).isFalse();
    }

    @Test
    void signsAndVerifiesHexEncodedSignatures() {
        byte[] data = "redirect-target".getBytes(StandardCharsets.UTF_8);

        String signatureHex = facade.hmacSignatures().signHex(keyId, data);

        assertThat(signatureHex).hasSize(64).matches("[0-9a-f]{64}");
        assertThat(facade.hmacSignatures().verifyHex(keyId, data, signatureHex)).isTrue();
        assertThat(facade.hmacSignatures().verifyHex(keyId, data, "00".repeat(32))).isFalse();
    }

    @Test
    void wrapsUnknownKeyInCryptoException() {
        assertThatExceptionOfType(CryptoException.class)
                .isThrownBy(() -> facade.hmacSignatures().sign("missing-key", new byte[] {1}))
                .withMessage("cannot compute hmac signature with key missing-key");
        assertThatExceptionOfType(CryptoException.class)
                .isThrownBy(() -> facade.hmacSignatures().verify("missing-key", new byte[] {1}, new byte[32]))
                .withMessage("cannot verify hmac signature with key missing-key");
    }

    @Test
    void rejectsInvalidArguments() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> facade.hmacSignatures().sign(" ", new byte[] {1}))
                .withMessage("keyId must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> facade.hmacSignatures().sign("not a valid key id", new byte[] {1}));
        assertThatNullPointerException()
                .isThrownBy(() -> facade.hmacSignatures().sign(keyId, null))
                .withMessage("data must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> facade.hmacSignatures().verify(keyId, new byte[] {1}, null))
                .withMessage("signature must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> facade.hmacSignatures().verifyHex(keyId, new byte[] {1}, null))
                .withMessage("signatureHex must not be null");
    }

    @Test
    void rejectsMalformedHexSignature() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> facade.hmacSignatures().verifyHex(keyId, new byte[] {1}, "not-hex"));
    }
}