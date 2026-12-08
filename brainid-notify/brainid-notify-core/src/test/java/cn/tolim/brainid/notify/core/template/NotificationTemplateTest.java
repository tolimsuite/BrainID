package cn.tolim.brainid.notify.core.template;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class NotificationTemplateTest {

    @Test
    void keepsSubjectAndBody() {
        NotificationTemplate template = new NotificationTemplate("Welcome", "Hello there");

        assertThat(template.subject()).isEqualTo("Welcome");
        assertThat(template.body()).isEqualTo("Hello there");
    }

    @Test
    void normalizesBlankSubjectToNull() {
        NotificationTemplate template = new NotificationTemplate("   ", "Hello there");

        assertThat(template.subject()).isNull();
    }

    @Test
    void rejectsNullBody() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new NotificationTemplate("Welcome", null))
                .withMessage("body must not be blank");
    }

    @Test
    void rejectsBlankBody() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new NotificationTemplate("Welcome", "   "))
                .withMessage("body must not be blank");
    }
}