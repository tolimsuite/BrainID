package cn.tolim.brainid.authentication.sms.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import cn.tolim.brainid.authentication.core.domain.CodeChannel;
import cn.tolim.brainid.notify.core.Notification;
import cn.tolim.brainid.notify.core.NotificationChannel;
import cn.tolim.brainid.notify.core.NotificationSender;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class SmsCodeSenderTest {

    private static final String PHONE = "+8610000000001";
    private static final String CODE = "482915";

    private final NotificationSender notificationSender = mock(NotificationSender.class);
    private final SmsCodeSender sender = new SmsCodeSender(notificationSender);

    @Test
    void reportsSmsChannel() {
        assertThat(sender.channel()).isEqualTo(CodeChannel.SMS);
    }

    @Test
    void sendsCodeAsSmsTemplateParameter() {
        sender.send(PHONE, CODE);

        Notification notification = captureSingleNotification();
        assertThat(notification.channel()).isEqualTo(NotificationChannel.SMS);
        assertThat(notification.recipient()).isEqualTo(PHONE);
        assertThat(notification.subject()).isNull();
        assertThat(notification.body()).isEqualTo(CODE);
    }

    @Test
    void rejectsBlankPhoneNumberBeforeTheTransport() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> sender.send(" ", CODE))
                .withMessage("phone number must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> sender.send(null, CODE))
                .withMessage("phone number must not be blank");
        verifyNoInteractions(notificationSender);
    }

    @Test
    void rejectsBlankCodeBeforeTheTransport() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> sender.send(PHONE, ""))
                .withMessage("verification code must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> sender.send(PHONE, null))
                .withMessage("verification code must not be blank");
        verifyNoInteractions(notificationSender);
    }

    private Notification captureSingleNotification() {
        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationSender).send(captor.capture());
        return captor.getValue();
    }
}