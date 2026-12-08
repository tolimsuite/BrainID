package cn.tolim.brainid.notify.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import cn.tolim.brainid.notify.core.Notification;
import cn.tolim.brainid.notify.core.NotificationChannel;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

class EmailNotificationSenderTest {

    private static final String FROM = "no-reply@example.com";
    private static final String RECIPIENT = "user@example.com";
    private static final String DEFAULT_SUBJECT = "BrainID notification";
    private static final String BODY = "A new device signed in to your BrainID account.";

    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final EmailNotificationSender sender = new EmailNotificationSender(
            mailSender, new EmailNotificationProperties(FROM, DEFAULT_SUBJECT));

    @Test
    void reportsEmailChannel() {
        assertThat(sender.channel()).isEqualTo(NotificationChannel.EMAIL);
    }

    @Test
    void sendsMessageWithNotificationSubjectAndBody() {
        Notification notification =
                new Notification(NotificationChannel.EMAIL, RECIPIENT, "Security alert", BODY);

        sender.send(notification);

        SimpleMailMessage message = captureSingleMessage();
        assertThat(message.getFrom()).isEqualTo(FROM);
        assertThat(message.getTo()).containsExactly(RECIPIENT);
        assertThat(message.getSubject()).isEqualTo("Security alert");
        assertThat(message.getText()).isEqualTo(BODY);
    }

    @Test
    void sendsMessageWithDefaultSubjectWhenNotificationSubjectIsAbsent() {
        Notification notification = new Notification(NotificationChannel.EMAIL, RECIPIENT, null, BODY);

        sender.send(notification);

        SimpleMailMessage message = captureSingleMessage();
        assertThat(message.getSubject()).isEqualTo(DEFAULT_SUBJECT);
        assertThat(message.getText()).isEqualTo(BODY);
    }

    @Test
    void sendsMessageWithDefaultSubjectWhenNotificationSubjectIsBlank() {
        Notification notification = new Notification(NotificationChannel.EMAIL, RECIPIENT, "   ", BODY);

        sender.send(notification);

        assertThat(captureSingleMessage().getSubject()).isEqualTo(DEFAULT_SUBJECT);
    }

    @Test
    void propagatesMailSenderFailure() {
        MailSendException failure = new MailSendException("SMTP unavailable");
        doThrow(failure).when(mailSender).send(any(SimpleMailMessage.class));
        Notification notification =
                new Notification(NotificationChannel.EMAIL, RECIPIENT, "Security alert", BODY);

        assertThatThrownBy(() -> sender.send(notification)).isSameAs(failure);
    }

    private SimpleMailMessage captureSingleMessage() {
        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        return captor.getValue();
    }
}