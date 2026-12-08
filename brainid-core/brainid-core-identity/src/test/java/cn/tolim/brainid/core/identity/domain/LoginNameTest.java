package cn.tolim.brainid.core.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class LoginNameTest {

    @Test
    void normalizesWhitespaceAndCase() {
        assertThat(LoginName.of("  Admin.User@Example.COM ").value())
                .isEqualTo("admin.user@example.com");
    }

    @Test
    void acceptsBoundaryLengths() {
        assertThat(LoginName.of("abc").value()).isEqualTo("abc");
        assertThat(LoginName.of("a".repeat(64)).value()).isEqualTo("a".repeat(64));
    }

    @Test
    void rejectsNullInput() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LoginName.of(null))
                .withMessage("loginName must not be null");
    }

    @Test
    void rejectsTooShortLoginName() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LoginName.of("ab"))
                .withMessageContaining("loginName must match");
    }

    @Test
    void rejectsTooLongLoginName() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LoginName.of("a".repeat(65)))
                .withMessageContaining("loginName must match");
    }

    @Test
    void rejectsInvalidCharacters() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LoginName.of("admin user"))
                .withMessageContaining("loginName must match");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LoginName.of("admin:user"))
                .withMessageContaining("loginName must match");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new LoginName("Admin"))
                .withMessageContaining("loginName must match");
    }
}