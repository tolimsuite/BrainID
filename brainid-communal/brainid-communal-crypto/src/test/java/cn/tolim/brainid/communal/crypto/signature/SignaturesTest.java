package cn.tolim.brainid.communal.crypto.signature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.nio.charset.StandardCharsets;

import cn.tolim.brainid.communal.crypto.error.CryptoException;
import cn.tolim.spissatus4j.contract.api.Spissatus;
import cn.tolim.spissatus4j.contract.policy.CallerContext;
import cn.tolim.spissatus4j.core.builder.SpissatusBuilders;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SignaturesTest {

    private Spissatus spissatus;
    private Signatures signatures;

    @BeforeEach
    void setUp() {
        spissatus = SpissatusBuilders.builder()
                .discoverModules(true)
                .failClosed(true)
                .build();
        signatures = new Signatures(spissatus.crypto(), spissatus.keyManager(), CallerContext.system());
    }

    @AfterEach
    void tearDown() {
        spissatus.close();
    }

    @Test
    void signsAndVerifiesPayload() {
        String keyId = signatures.createRsaKey(2048);
        byte[] data = "payload".getBytes(StandardCharsets.UTF_8);

        byte[] signature = signatures.sign(keyId, data);

        assertThat(signature).isNotEmpty();
        assertThat(signatures.verify(keyId, data, signature)).isTrue();
    }

    @Test
    void detectsTamperedPayload() {
        String keyId = signatures.createRsaKey(2048);
        byte[] signature = signatures.sign(keyId, "payload".getBytes(StandardCharsets.UTF_8));

        assertThat(signatures.verify(keyId, "payloaD".getBytes(StandardCharsets.UTF_8), signature)).isFalse();
    }

    @Test
    void detectsCorruptedSignature() {
        String keyId = signatures.createRsaKey(2048);
        byte[] data = "payload".getBytes(StandardCharsets.UTF_8);
        byte[] corrupted = signatures.sign(keyId, data);
        corrupted[0] ^= 0x01;

        assertThat(signatures.verify(keyId, data, corrupted)).isFalse();
    }

    @Test
    void detectsForeignKey() {
        String firstKey = signatures.createRsaKey(2048);
        String secondKey = signatures.createRsaKey(2048);
        byte[] data = "payload".getBytes(StandardCharsets.UTF_8);
        byte[] signature = signatures.sign(firstKey, data);

        assertThat(signatures.verify(secondKey, data, signature)).isFalse();
    }

    @Test
    void supportsHexRoundTrip() {
        String keyId = signatures.createRsaKey(2048);
        byte[] data = "payload".getBytes(StandardCharsets.UTF_8);

        String signatureHex = signatures.signHex(keyId, data);

        assertThat(signatureHex).matches("[0-9a-f]+");
        assertThat(signatures.verifyHex(keyId, data, signatureHex)).isTrue();
        assertThatIllegalArgumentException()
                .isThrownBy(() -> signatures.verifyHex(keyId, data, "zz"));
    }

    @Test
    void rejectsSmallKeyBits() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> signatures.createRsaKey(1024))
                .withMessage("keyBits must be at least 2048");
    }

    @Test
    void rejectsBlankKeyIdAndMissingInputs() {
        byte[] data = "payload".getBytes(StandardCharsets.UTF_8);
        assertThatIllegalArgumentException()
                .isThrownBy(() -> signatures.sign(" ", data))
                .withMessage("keyId must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> signatures.verify(" ", data, new byte[1]))
                .withMessage("keyId must not be blank");
        assertThatExceptionOfType(NullPointerException.class)
                .isThrownBy(() -> signatures.sign("any-key", null));
    }

    @Test
    void wrapsSigningWithUnknownKey() {
        assertThatExceptionOfType(CryptoException.class)
                .isThrownBy(() -> signatures.sign("missing-key", "payload".getBytes(StandardCharsets.UTF_8)));
    }
}