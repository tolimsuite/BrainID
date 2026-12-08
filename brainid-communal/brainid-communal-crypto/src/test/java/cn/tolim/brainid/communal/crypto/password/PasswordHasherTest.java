package cn.tolim.brainid.communal.crypto.password;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;

class PasswordHasherTest {

    private CryptoFacade facade;

    @BeforeEach
    void setUp() {
        facade = CryptoFacade.create();
    }

    @AfterEach
    void tearDown() {
        facade.close();
    }

    @Test
    void hashesAndVerifiesPasswords() {
        String encoded = facade.passwordHasher().hash("p@ssw0rd");

        assertThat(encoded).startsWith("argon2id$19$");
        assertThat(facade.passwordHasher().matches("p@ssw0rd", encoded)).isTrue();
        assertThat(facade.passwordHasher().matches("wrong-password", encoded)).isFalse();
    }

    @Test
    void usesUniqueSalts() {
        String first = facade.passwordHasher().hash("same-password");
        String second = facade.passwordHasher().hash("same-password");

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void rejectsMalformedEncoding() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> facade.passwordHasher().matches("password", "not-a-hash"))
                .withMessage("encoded password is malformed");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> facade.passwordHasher().matches("password", "argon2id$16$65536:3:1$c2FsdA$aGFzaA"))
                .withMessage("encoded password is malformed");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> facade.passwordHasher().matches("password", "argon2id$19$65536:3:1$@@@$@@@"))
                .withMessage("encoded password is malformed");
    }

    @Test
    void rejectsBlankEncoding() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> facade.passwordHasher().matches("password", " "))
                .withMessage("encoded must not be blank");
    }

    @Test
    void rejectsNullPassword() {
        assertThatNullPointerException()
                .isThrownBy(() -> facade.passwordHasher().hash(null))
                .withMessage("password must not be null");
    }

    @Test
    void doesNotNeedRehashForCurrentEncoding() {
        String encoded = facade.passwordHasher().hash("p@ssw0rd");

        assertThat(facade.passwordHasher().needsRehash(encoded)).isFalse();
    }

    @Test
    void needsRehashWhenMemoryIsBelowBaseline() {
        assertThat(facade.passwordHasher().needsRehash("argon2id$19$32768:3:1$c2FsdA$aGFzaA")).isTrue();
    }

    @Test
    void needsRehashWhenIterationsAreBelowBaseline() {
        assertThat(facade.passwordHasher().needsRehash("argon2id$19$65536:2:1$c2FsdA$aGFzaA")).isTrue();
    }

    @Test
    void needsRehashWhenVersionDiffers() {
        assertThat(facade.passwordHasher().needsRehash("argon2id$18$65536:3:1$c2FsdA$aGFzaA")).isTrue();
    }

    @Test
    void needsRehashRejectsMalformedEncoding() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> facade.passwordHasher().needsRehash("not-a-hash"))
                .withMessage("encoded password is malformed");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> facade.passwordHasher().needsRehash("argon2id$19$0:3:1$c2FsdA$aGFzaA"))
                .withMessage("encoded password is malformed");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> facade.passwordHasher().needsRehash("argon2id$19$65536:0:1$c2FsdA$aGFzaA"))
                .withMessage("encoded password is malformed");
    }

    @Test
    void needsRehashRejectsBlankEncoding() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> facade.passwordHasher().needsRehash(" "))
                .withMessage("encoded must not be blank");
    }
}