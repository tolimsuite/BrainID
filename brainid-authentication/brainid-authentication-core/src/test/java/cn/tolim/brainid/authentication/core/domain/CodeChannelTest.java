package cn.tolim.brainid.authentication.core.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class CodeChannelTest {

    @Test
    void normalizesEmailSubject() {
        assertThat(CodeChannel.EMAIL.normalizeSubject("  User@Example.COM  "))
                .isEqualTo("user@example.com");
    }

    @Test
    void normalizesSmsSubjectWithoutChangingCase() {
        assertThat(CodeChannel.SMS.normalizeSubject("  +8613800138000  "))
                .isEqualTo("+8613800138000");
    }

    @Test
    void rejectsBlankSubject() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> CodeChannel.EMAIL.normalizeSubject(" "))
                .withMessage("subject must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> CodeChannel.SMS.normalizeSubject(null))
                .withMessage("subject must not be blank");
    }

    @Test
    void exposesProviderAndMethod() {
        assertThat(CodeChannel.EMAIL.provider()).isEqualTo("email");
        assertThat(CodeChannel.EMAIL.method()).isEqualTo(AuthenticationMethod.EMAIL_CODE);
        assertThat(CodeChannel.SMS.provider()).isEqualTo("sms");
        assertThat(CodeChannel.SMS.method()).isEqualTo(AuthenticationMethod.SMS_CODE);
    }
}