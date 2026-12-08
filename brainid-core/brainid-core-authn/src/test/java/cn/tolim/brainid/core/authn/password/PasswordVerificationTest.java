package cn.tolim.brainid.core.authn.password;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class PasswordVerificationTest {

    @Test
    void allowsRehashWhenMatched() {
        new PasswordVerification(true, true);
    }

    @Test
    void rejectsRehashWhenNotMatched() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PasswordVerification(false, true))
                .withMessage("needsRehash requires a matched password");
    }
}