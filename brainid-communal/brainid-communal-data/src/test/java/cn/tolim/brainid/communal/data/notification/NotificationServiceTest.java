package cn.tolim.brainid.communal.data.notification;

import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotificationServiceTest {

    private final RecordingSender sender = new RecordingSender();

    private final RecordingLogStore logs = new RecordingLogStore();

    private final NotificationService service = new NotificationService(logs, List.of(sender));

    @Test
    void sendsAnEnabledTemplateAndLogsTheDelivery() {
        NotificationLog log = service.send(template(NotificationService.STATUS_ENABLED), "alice",
                Map.of("name", "alice"));

        assertThat(sender.sent).containsExactly("alice|Hello alice|Your account changed");
        assertThat(log.status()).isEqualTo(NotificationService.STATUS_SENT);
        assertThat(logs.inserted).singleElement()
                .satisfies(stored -> assertThat(stored.status())
                        .isEqualTo(NotificationService.STATUS_SENT));
    }

    @Test
    void refusesToSendADisabledTemplate() {
        assertThatThrownBy(() -> service.send(template(NotificationService.STATUS_ENABLED + 1),
                "alice", Map.of("name", "alice")))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("NOTIFICATION_TEMPLATE_DISABLED"));
        assertThat(sender.sent).isEmpty();
        assertThat(logs.inserted).isEmpty();
    }

    @Test
    void keepsTheDeliveryErrorCodeAndLogsTheFailure() {
        sender.failure = new NotificationDeliveryException("SMS_PROVIDER_UNAVAILABLE",
                "No SMS provider is configured for the institution");

        assertThatThrownBy(() -> service.send(template(NotificationService.STATUS_ENABLED),
                "alice", Map.of("name", "alice")))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SMS_PROVIDER_UNAVAILABLE"));
        assertThat(logs.inserted).singleElement().satisfies(stored -> {
            assertThat(stored.status()).isEqualTo(NotificationService.STATUS_FAILED);
            assertThat(stored.error()).contains("No SMS provider");
        });
    }

    @Test
    void rejectsAChannelWithoutAConfiguredSender() {
        NotificationService emailOnly = new NotificationService(logs, List.of());

        assertThatThrownBy(() -> emailOnly.send(template(NotificationService.STATUS_ENABLED),
                "alice", Map.of("name", "alice")))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SMS_PROVIDER_UNAVAILABLE"));
    }

    private static NotificationTemplate template(int status) {
        return new NotificationTemplate("template-1", "inst-1", "ACCOUNT_CHANGED",
                NotificationChannel.SMS, "en", "Hello ${name}", "Your account changed", status,
                "admin", Instant.EPOCH);
    }

    private static final class RecordingSender implements NotificationSender {

        private final List<String> sent = new ArrayList<>();

        private NotificationDeliveryException failure;

        @Override
        public NotificationChannel channel() {
            return NotificationChannel.SMS;
        }

        @Override
        public void send(String instId, String recipient, String subject, String body) {
            if (failure != null) {
                throw failure;
            }
            sent.add(recipient + '|' + subject + '|' + body);
        }
    }

    private static final class RecordingLogStore extends NotificationLogStore {

        private final List<NotificationLog> inserted = new ArrayList<>();

        private RecordingLogStore() {
            super(null);
        }

        @Override
        public void insert(NotificationLog log) {
            inserted.add(log);
        }
    }
}