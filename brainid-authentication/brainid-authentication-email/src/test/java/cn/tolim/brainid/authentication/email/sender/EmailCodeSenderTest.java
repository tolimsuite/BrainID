package cn.tolim.brainid.authentication.email.sender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import cn.tolim.brainid.authentication.core.domain.CodeChannel;
import cn.tolim.brainid.authentication.email.config.EmailCodeProperties;
import cn.tolim.brainid.notify.core.Notification;
import cn.tolim.brainid.notify.core.NotificationChannel;
import cn.tolim.brainid.notify.core.NotificationSender;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class EmailCodeSenderTest {

    private static final String RECIPIENT = "user@example.com";
    private static final String CODE = "482913";

    private final NotificationSender notificationSender = mock(NotificationSender.class);
    private final EmailCodeSender sender = new EmailCodeSender(
            notificationSender,
            new EmailCodeProperties("BrainID verification code", "Your verification code is {code}."));

    @Test
    void reportsEmailChannel() {
        assertThat(sender.channel()).isEqualTo(CodeChannel.EMAIL);
    }

    @Test
    void sendsNotificationWithSubjectAndRenderedBody() {
        sender.send(RECIPIENT, CODE);

        Notification notification = captureSingleNotification();
        assertThat(notification.channel()).isEqualTo(NotificationChannel.EMAIL);
        assertThat(notification.recipient()).isEqualTo(RECIPIENT);
        assertThat(notification.subject()).isEqualTo("BrainID verification code");
        assertThat(notification.body()).isEqualTo("Your verification code is 482913.");
        assertThat(notification.body()).containsOnlyOnce(CODE);
    }

    @Test
    void sendsNotificationWithCustomSubjectAndBodyTemplate() {
        EmailCodeSender customSender = new EmailCodeSender(
                notificationSender,
                new EmailCodeProperties("Sign-in code", "Use {code} to sign in."));

        customSender.send(RECIPIENT, CODE);

        Notification notification = captureSingleNotification();
        assertThat(notification.subject()).isEqualTo("Sign-in code");
        assertThat(notification.body()).isEqualTo("Use 482913 to sign in.");
    }

    @Test
    void rejectsBlankRecipientBeforeContactingTransport() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> sender.send("   ", CODE))
                .withMessage("normalizedSubject must not be blank");
        verifyNoInteractions(notificationSender);
    }

    @Test
    void rejectsMissingRecipientBeforeContactingTransport() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> sender.send(null, CODE))
                .withMessage("normalizedSubject must not be blank");
        verifyNoInteractions(notificationSender);
    }

    @Test
    void rejectsBlankCodeBeforeContactingTransport() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> sender.send(RECIPIENT, "  "))
                .withMessage("code must not be blank");
        verifyNoInteractions(notificationSender);
    }

    @Test
    void rejectsMissingCodeBeforeContactingTransport() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> sender.send(RECIPIENT, null))
                .withMessage("code must not be blank");
        verifyNoInteractions(notificationSender);
    }

    private Notification captureSingleNotification() {
        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationSender).send(captor.capture());
        return captor.getValue();
    }
}