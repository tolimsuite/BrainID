package cn.tolim.brainid.core.authn.password;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import cn.tolim.brainid.core.authn.error.AuthnErrorCodes;
import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.Test;

class PasswordPolicyTest {

    private final PasswordPolicy policy = new PasswordPolicy(12, 128);

    @Test
    void acceptsMinimumLength() {
        policy.validate("a".repeat(12));
    }

    @Test
    void acceptsMaximumLength() {
        policy.validate("a".repeat(128));
    }

    @Test
    void rejectsPasswordBelowMinimum() {
        assertThatExceptionOfType(ValidationException.class)
                .isThrownBy(() -> policy.validate("a".repeat(11)))
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(AuthnErrorCodes.PASSWORD_TOO_SHORT);
                    assertThat(exception.getMessage()).isEqualTo("password must be at least 12 characters");
                });
    }

    @Test
    void rejectsPasswordAboveMaximum() {
        assertThatExceptionOfType(ValidationException.class)
                .isThrownBy(() -> policy.validate("a".repeat(129)))
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(AuthnErrorCodes.PASSWORD_TOO_LONG);
                    assertThat(exception.getMessage()).isEqualTo("password must be at most 128 characters");
                });
    }

    @Test
    void countsUnicodeCodePoints() {
        policy.validate("😀".repeat(12));

        assertThatExceptionOfType(ValidationException.class)
                .isThrownBy(() -> policy.validate("😀".repeat(11)))
                .satisfies(exception -> assertThat(exception.getCode()).isEqualTo(AuthnErrorCodes.PASSWORD_TOO_SHORT));
    }

    @Test
    void doesNotEchoThePasswordInTheMessage() {
        assertThatExceptionOfType(ValidationException.class)
                .isThrownBy(() -> policy.validate("s3cret"))
                .withMessageNotContaining("s3cret");
    }

    @Test
    void rejectsNullPassword() {
        assertThatNullPointerException()
                .isThrownBy(() -> policy.validate(null))
                .withMessage("password must not be null");
    }

    @Test
    void rejectsInvalidBounds() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PasswordPolicy(0, 10))
                .withMessage("minLength must be at least 1: 0");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PasswordPolicy(10, 9))
                .withMessage("maxLength must be at least minLength: 9");
    }
}