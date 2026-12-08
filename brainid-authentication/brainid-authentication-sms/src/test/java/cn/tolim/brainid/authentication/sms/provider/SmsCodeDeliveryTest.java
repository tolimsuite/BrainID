package cn.tolim.brainid.authentication.sms.provider;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.authentication.core.domain.AuthenticationResult;
import cn.tolim.brainid.authentication.core.domain.CodeChannel;
import cn.tolim.brainid.authentication.core.service.CodeAuthentication;
import cn.tolim.brainid.authentication.core.service.VerificationCodeFlow;
import cn.tolim.brainid.notify.core.Notification;
import cn.tolim.brainid.notify.core.NotificationChannel;
import cn.tolim.brainid.notify.core.NotificationSender;
import org.junit.jupiter.api.Test;

class SmsCodeDeliveryTest {

    private static final String CODE = "482915";
    private static final String PHONE = "+8613800138000";

    private final RecordingNotificationSender transport = new RecordingNotificationSender();
    private final VerificationCodeFlow flow =
            new VerificationCodeFlow(new FixedCodeAuthentication(), List.of(new SmsCodeSender(transport)));

    @Test
    void deliversTheCodeAsTheSingleSmsTemplateParameterToTheNormalizedPhone() {
        flow.requestCode(CodeChannel.SMS, "  " + PHONE + "  ");

        assertThat(transport.notifications).singleElement().satisfies(notification -> {
            assertThat(notification.channel()).isEqualTo(NotificationChannel.SMS);
            assertThat(notification.recipient()).isEqualTo(PHONE);
            assertThat(notification.subject()).isNull();
            assertThat(notification.body()).isEqualTo(CODE);
        });
    }

    private static final class FixedCodeAuthentication implements CodeAuthentication {

        @Override
        public Optional<String> issueCode(CodeChannel channel, String subject) {
            return Optional.of(CODE);
        }

        @Override
        public AuthenticationResult authenticateCode(CodeChannel channel, String subject, String code) {
            throw new UnsupportedOperationException("delivery test does not authenticate");
        }
    }

    private static final class RecordingNotificationSender implements NotificationSender {

        private final List<Notification> notifications = new ArrayList<>();

        @Override
        public NotificationChannel channel() {
            return NotificationChannel.SMS;
        }

        @Override
        public void send(Notification notification) {
            notifications.add(notification);
        }
    }
}