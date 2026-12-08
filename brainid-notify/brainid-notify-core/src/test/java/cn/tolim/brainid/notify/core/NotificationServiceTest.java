package cn.tolim.brainid.notify.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;

import cn.tolim.brainid.notify.core.support.RecordingNotificationSender;
import org.junit.jupiter.api.Test;

class NotificationServiceTest {

    @Test
    void routesNotificationToSenderRegisteredForItsChannel() {
        RecordingNotificationSender emailSender = new RecordingNotificationSender(NotificationChannel.EMAIL);
        RecordingNotificationSender smsSender = new RecordingNotificationSender(NotificationChannel.SMS);
        NotificationService service = new NotificationService(List.of(emailSender, smsSender));
        Notification notification = new Notification(NotificationChannel.SMS, "+10000", null, "Hello there");

        service.send(notification);

        assertThat(smsSender.received()).containsExactly(notification);
        assertThat(emailSender.received()).isEmpty();
    }

    @Test
    void rejectsDuplicateChannelSenders() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new NotificationService(List.of(
                        new RecordingNotificationSender(NotificationChannel.EMAIL),
                        new RecordingNotificationSender(NotificationChannel.EMAIL))))
                .withMessage("duplicate notification sender for channel EMAIL");
    }

    @Test
    void rejectsChannelWithoutSender() {
        NotificationService service =
                new NotificationService(List.of(new RecordingNotificationSender(NotificationChannel.EMAIL)));

        assertThatExceptionOfType(IllegalStateException.class)
                .isThrownBy(() -> service.send(
                        new Notification(NotificationChannel.SMS, "+10000", null, "Hello there")))
                .withMessage("no notification sender for channel SMS");
    }
}