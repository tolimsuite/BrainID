package cn.tolim.brainid.notify.core.template;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.notify.core.NotificationChannel;
import cn.tolim.brainid.notify.core.NotificationService;
import cn.tolim.brainid.notify.core.error.NotifyErrorCodes;
import cn.tolim.brainid.notify.core.support.RecordingNotificationSender;
import org.junit.jupiter.api.Test;

class LocalizedTemplatedNotificationServiceTest {

    private static final Locale CANADIAN_FRENCH = Locale.CANADA_FRENCH;

    @Test
    void rendersAndSendsWithRequestedLocale() {
        RecordingNotificationSender sender = new RecordingNotificationSender(NotificationChannel.EMAIL);
        RecordingProvider provider = new RecordingProvider(Optional.of(
                new NotificationTemplate("Bienvenue {name}", "Bonjour {name}")));
        LocalizedTemplatedNotificationService service = new LocalizedTemplatedNotificationService(
                new NotificationService(List.of(sender)), provider, new PlaceholderRenderer());

        service.send(
                "welcome-email",
                NotificationChannel.EMAIL,
                "user@example.com",
                CANADIAN_FRENCH,
                Map.of("name", "Alice"));

        assertThat(provider.lastCode).isEqualTo("welcome-email");
        assertThat(provider.lastLocale).isEqualTo(CANADIAN_FRENCH);
        assertThat(sender.received()).singleElement().satisfies(notification -> {
            assertThat(notification.channel()).isEqualTo(NotificationChannel.EMAIL);
            assertThat(notification.recipient()).isEqualTo("user@example.com");
            assertThat(notification.subject()).isEqualTo("Bienvenue Alice");
            assertThat(notification.body()).isEqualTo("Bonjour Alice");
        });
    }

    @Test
    void sendsNotificationWithoutSubjectWhenTemplateHasNoSubject() {
        RecordingNotificationSender sender = new RecordingNotificationSender(NotificationChannel.SMS);
        LocalizedTemplatedNotificationService service = new LocalizedTemplatedNotificationService(
                new NotificationService(List.of(sender)),
                (code, locale) -> Optional.of(new NotificationTemplate(null, "Votre code est {code}")),
                new PlaceholderRenderer());

        service.send(
                "login-code",
                NotificationChannel.SMS,
                "+10000",
                Locale.FRENCH,
                Map.of("code", "798213"));

        assertThat(sender.received()).singleElement().satisfies(notification -> {
            assertThat(notification.subject()).isNull();
            assertThat(notification.body()).isEqualTo("Votre code est 798213");
        });
    }

    @Test
    void rejectsMissingTemplateForRequestedLocale() {
        RecordingNotificationSender sender = new RecordingNotificationSender(NotificationChannel.EMAIL);
        LocalizedTemplatedNotificationService service = new LocalizedTemplatedNotificationService(
                new NotificationService(List.of(sender)),
                (code, locale) -> Optional.empty(),
                new PlaceholderRenderer());

        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> service.send(
                        "missing", NotificationChannel.EMAIL, "user@example.com", Locale.ENGLISH, Map.of()))
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(NotifyErrorCodes.NOTIFICATION_TEMPLATE_NOT_FOUND);
                    assertThat(exception.getMessage()).isEqualTo("notification template not found: missing");
                });
        assertThat(sender.received()).isEmpty();
    }

    @Test
    void rejectsBlankTemplateCode() {
        LocalizedTemplatedNotificationService service = new LocalizedTemplatedNotificationService(
                new NotificationService(List.of(new RecordingNotificationSender(NotificationChannel.EMAIL))),
                neverConsultedProvider(),
                new PlaceholderRenderer());

        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.send(
                        null, NotificationChannel.EMAIL, "user@example.com", Locale.ENGLISH, Map.of()))
                .withMessage("templateCode must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.send(
                        "   ", NotificationChannel.EMAIL, "user@example.com", Locale.ENGLISH, Map.of()))
                .withMessage("templateCode must not be blank");
    }

    @Test
    void rejectsNullVariables() {
        LocalizedTemplatedNotificationService service = new LocalizedTemplatedNotificationService(
                new NotificationService(List.of(new RecordingNotificationSender(NotificationChannel.EMAIL))),
                neverConsultedProvider(),
                new PlaceholderRenderer());

        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.send(
                        "welcome-email", NotificationChannel.EMAIL, "user@example.com", Locale.ENGLISH, null))
                .withMessage("variables must not be null");
    }

    private static TemplateProvider neverConsultedProvider() {
        return (code, locale) -> {
            throw new AssertionError("template provider must not be consulted: " + code + " " + locale);
        };
    }

    private static final class RecordingProvider implements TemplateProvider {

        private final Optional<NotificationTemplate> template;
        private String lastCode;
        private Locale lastLocale;

        private RecordingProvider(Optional<NotificationTemplate> template) {
            this.template = template;
        }

        @Override
        public Optional<NotificationTemplate> find(String code, Locale locale) {
            lastCode = code;
            lastLocale = locale;
            return template;
        }
    }

    private static final class PlaceholderRenderer implements TemplateRenderer {

        @Override
        public String render(String template, Map<String, String> variables) {
            String rendered = template;
            for (Map.Entry<String, String> variable : variables.entrySet()) {
                rendered = rendered.replace("{" + variable.getKey() + "}", variable.getValue());
            }
            return rendered;
        }
    }
}