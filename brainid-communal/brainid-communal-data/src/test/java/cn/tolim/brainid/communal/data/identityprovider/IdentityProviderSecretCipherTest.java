package cn.tolim.brainid.communal.data.identityprovider;

import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class IdentityProviderSecretCipherTest {

    @BeforeAll
    static void configureReciprocalKey() {
        PasswordReciprocal.setReciprocalKey("0123456789abcdef0123456789abcdef");
    }

    @Test
    void encryptsAnApiKeyIntoADifferentValueThatRoundTrips() {
        String apiKey = "provider-api-key";

        String ciphertext = IdentityProviderSecretCipher.encrypt(apiKey);

        assertThat(ciphertext).isNotEqualTo(apiKey);
        assertThat(ciphertext).doesNotContain(apiKey);
        assertThat(IdentityProviderSecretCipher.decrypt(ciphertext)).isEqualTo(apiKey);
    }

    @Test
    void decryptsAMissingCiphertextToNull() {
        assertThat(IdentityProviderSecretCipher.decrypt(null)).isNull();
        assertThat(IdentityProviderSecretCipher.decrypt("")).isNull();
    }
}