package cn.tolim.brainid.notify.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class NotificationTest {

    @Test
    void keepsAllValuesWhenSubjectPresent() {
        Notification notification =
                new Notification(NotificationChannel.EMAIL, " User@Example.com ", "Welcome", "Hello there");

        assertThat(notification.channel()).isEqualTo(NotificationChannel.EMAIL);
        assertThat(notification.recipient()).isEqualTo(" User@Example.com ");
        assertThat(notification.subject()).isEqualTo("Welcome");
        assertThat(notification.body()).isEqualTo("Hello there");
    }

    @Test
    void normalizesBlankSubjectToNull() {
        Notification notification = new Notification(NotificationChannel.SMS, "+10000", "   ", "Hello there");

        assertThat(notification.subject()).isNull();
    }

    @Test
    void keepsNullSubject() {
        Notification notification = new Notification(NotificationChannel.SMS, "+10000", null, "Hello there");

        assertThat(notification.subject()).isNull();
    }

    @Test
    void rejectsNullChannel() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Notification(null, "user@example.com", "Welcome", "Hello there"))
                .withMessage("channel must not be null");
    }

    @Test
    void rejectsNullRecipient() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Notification(NotificationChannel.EMAIL, null, "Welcome", "Hello there"))
                .withMessage("recipient must not be blank");
    }

    @Test
    void rejectsBlankRecipient() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Notification(NotificationChannel.EMAIL, "   ", "Welcome", "Hello there"))
                .withMessage("recipient must not be blank");
    }

    @Test
    void rejectsNullBody() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Notification(NotificationChannel.EMAIL, "user@example.com", "Welcome", null))
                .withMessage("body must not be blank");
    }

    @Test
    void rejectsBlankBody() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Notification(NotificationChannel.EMAIL, "user@example.com", "Welcome", "  "))
                .withMessage("body must not be blank");
    }
}