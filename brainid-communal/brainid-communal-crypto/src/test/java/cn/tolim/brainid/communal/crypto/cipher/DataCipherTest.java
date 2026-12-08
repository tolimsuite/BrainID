package cn.tolim.brainid.communal.crypto.cipher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.Set;

import cn.tolim.brainid.communal.crypto.error.CryptoException;
import cn.tolim.spissatus4j.contract.algorithm.AlgorithmId;
import cn.tolim.spissatus4j.contract.algorithm.KeyUsage;
import cn.tolim.spissatus4j.contract.api.Spissatus;
import cn.tolim.spissatus4j.contract.key.KeyGenerationRequest;
import cn.tolim.spissatus4j.contract.key.KeyId;
import cn.tolim.spissatus4j.contract.key.KeyType;
import cn.tolim.spissatus4j.contract.policy.CallerContext;
import cn.tolim.spissatus4j.core.builder.SpissatusBuilders;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DataCipherTest {

    private Spissatus spissatus;
    private DataCipher cipher;

    @BeforeEach
    void setUp() {
        spissatus = SpissatusBuilders.builder()
                .discoverModules(true)
                .failClosed(true)
                .build();
        CallerContext caller = CallerContext.system();
        spissatus.keyManager().generate(KeyGenerationRequest.builder(
                        KeyType.AES, AlgorithmId.AES_GCM, Set.of(KeyUsage.ENCRYPT, KeyUsage.DECRYPT))
                .keyId(KeyId.of("test-aes"))
                .keyBits(256)
                .build(), caller);
        cipher = new DataCipher(spissatus, caller);
    }

    @AfterEach
    void tearDown() {
        spissatus.close();
    }

    @Test
    void sealsAndOpensText() {
        String sealed = cipher.seal("test-aes", "secret-value");

        assertThat(sealed).doesNotContain("secret-value");
        assertThat(cipher.open(sealed)).isEqualTo("secret-value");
    }

    @Test
    void producesDifferentCiphertextsForSamePlaintext() {
        String first = cipher.seal("test-aes", "secret-value");
        String second = cipher.seal("test-aes", "secret-value");

        assertThat(first).isNotEqualTo(second);
        assertThat(cipher.open(first)).isEqualTo("secret-value");
        assertThat(cipher.open(second)).isEqualTo("secret-value");
    }

    @Test
    void rejectsTamperedSealedText() {
        String sealed = cipher.seal("test-aes", "secret-value");
        String tampered = sealed.substring(0, sealed.length() - 4);

        assertThatExceptionOfType(CryptoException.class)
                .isThrownBy(() -> cipher.open(tampered));
    }

    @Test
    void rejectsBlankArguments() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> cipher.seal(" ", "value"))
                .withMessage("keyId must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> cipher.open(" "))
                .withMessage("sealedText must not be blank");
    }

    @Test
    void wrapsUnknownKeyInCryptoException() {
        assertThatExceptionOfType(CryptoException.class)
                .isThrownBy(() -> cipher.seal("missing-key", "secret-value"))
                .withMessage("cannot seal data with key missing-key");
    }

    @Test
    void rejectsMalformedKeyIdAsIllegalArgument() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> cipher.seal("not a valid key id", "secret-value"));
    }
}