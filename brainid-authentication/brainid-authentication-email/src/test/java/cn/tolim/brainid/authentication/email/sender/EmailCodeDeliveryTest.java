package cn.tolim.brainid.authentication.email.sender;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.authentication.core.domain.AuthenticationResult;
import cn.tolim.brainid.authentication.core.domain.CodeChannel;
import cn.tolim.brainid.authentication.core.service.CodeAuthentication;
import cn.tolim.brainid.authentication.core.service.VerificationCodeFlow;
import cn.tolim.brainid.authentication.email.config.EmailCodeProperties;
import cn.tolim.brainid.notify.core.Notification;
import cn.tolim.brainid.notify.core.NotificationChannel;
import cn.tolim.brainid.notify.core.NotificationSender;
import org.junit.jupiter.api.Test;

class EmailCodeDeliveryTest {

    private static final String CODE = "482913";

    private final RecordingNotificationSender transport = new RecordingNotificationSender();
    private final EmailCodeSender sender =
            new EmailCodeSender(transport, new EmailCodeProperties("Sign-in code", "Use {code} to sign in."));
    private final VerificationCodeFlow flow =
            new VerificationCodeFlow(new FixedCodeAuthentication(), List.of(sender));

    @Test
    void deliversRenderedTemplateToTheNormalizedEmailRecipient() {
        flow.requestCode(CodeChannel.EMAIL, "  User@Example.COM  ");

        assertThat(transport.notifications).singleElement().satisfies(notification -> {
            assertThat(notification.channel()).isEqualTo(NotificationChannel.EMAIL);
            assertThat(notification.recipient()).isEqualTo("user@example.com");
            assertThat(notification.subject()).isEqualTo("Sign-in code");
            assertThat(notification.body()).isEqualTo("Use 482913 to sign in.");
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
            return NotificationChannel.EMAIL;
        }

        @Override
        public void send(Notification notification) {
            notifications.add(notification);
        }
    }
}