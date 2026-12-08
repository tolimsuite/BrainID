package cn.tolim.brainid.notify.core.template;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.entry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.notify.core.NotificationChannel;
import cn.tolim.brainid.notify.core.NotificationService;
import cn.tolim.brainid.notify.core.error.NotifyErrorCodes;
import cn.tolim.brainid.notify.core.support.RecordingNotificationSender;
import org.junit.jupiter.api.Test;

class TemplatedNotificationServiceTest {

    @Test
    void rendersSubjectAndBodyAndSendsNotification() {
        PlaceholderRenderer renderer = new PlaceholderRenderer();
        RecordingNotificationSender sender = new RecordingNotificationSender(NotificationChannel.EMAIL);
        TemplatedNotificationService service = new TemplatedNotificationService(
                new NotificationService(List.of(sender)),
                code -> Optional.of(new NotificationTemplate("Welcome {{name}}", "Hello {{name}}")),
                renderer);

        service.send("welcome-email", NotificationChannel.EMAIL, "user@example.com", Map.of("name", "Alice"));

        assertThat(sender.received()).singleElement().satisfies(notification -> {
            assertThat(notification.channel()).isEqualTo(NotificationChannel.EMAIL);
            assertThat(notification.recipient()).isEqualTo("user@example.com");
            assertThat(notification.subject()).isEqualTo("Welcome Alice");
            assertThat(notification.body()).isEqualTo("Hello Alice");
        });
        assertThat(renderer.renderedTemplates).containsExactly("Welcome {{name}}", "Hello {{name}}");
    }

    @Test
    void sendsNotificationWithoutSubjectWhenTemplateHasNoSubject() {
        PlaceholderRenderer renderer = new PlaceholderRenderer();
        RecordingNotificationSender sender = new RecordingNotificationSender(NotificationChannel.SMS);
        TemplatedNotificationService service = new TemplatedNotificationService(
                new NotificationService(List.of(sender)),
                code -> Optional.of(new NotificationTemplate(null, "Your code is {{code}}")),
                renderer);

        service.send("login-code", NotificationChannel.SMS, "+10000", Map.of("code", "798213"));

        assertThat(sender.received()).singleElement().satisfies(notification -> {
            assertThat(notification.channel()).isEqualTo(NotificationChannel.SMS);
            assertThat(notification.recipient()).isEqualTo("+10000");
            assertThat(notification.subject()).isNull();
            assertThat(notification.body()).isEqualTo("Your code is 798213");
        });
        assertThat(renderer.renderedTemplates).containsExactly("Your code is {{code}}");
    }

    @Test
    void rejectsUnknownTemplate() {
        RecordingNotificationSender sender = new RecordingNotificationSender(NotificationChannel.EMAIL);
        TemplatedNotificationService service = new TemplatedNotificationService(
                new NotificationService(List.of(sender)), code -> Optional.empty(), new PlaceholderRenderer());

        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> service.send("missing", NotificationChannel.EMAIL, "user@example.com", Map.of()))
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(NotifyErrorCodes.NOTIFICATION_TEMPLATE_NOT_FOUND);
                    assertThat(exception.getMessage()).isEqualTo("notification template not found: missing");
                });
        assertThat(sender.received()).isEmpty();
    }

    @Test
    void rejectsBlankTemplateCode() {
        TemplatedNotificationService service = new TemplatedNotificationService(
                new NotificationService(List.of(new RecordingNotificationSender(NotificationChannel.EMAIL))),
                neverConsultedStore(),
                new PlaceholderRenderer());

        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.send(null, NotificationChannel.EMAIL, "user@example.com", Map.of()))
                .withMessage("templateCode must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.send("", NotificationChannel.EMAIL, "user@example.com", Map.of()))
                .withMessage("templateCode must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.send("   ", NotificationChannel.EMAIL, "user@example.com", Map.of()))
                .withMessage("templateCode must not be blank");
    }

    @Test
    void rejectsNullVariables() {
        TemplatedNotificationService service = new TemplatedNotificationService(
                new NotificationService(List.of(new RecordingNotificationSender(NotificationChannel.EMAIL))),
                neverConsultedStore(),
                new PlaceholderRenderer());

        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.send("welcome-email", NotificationChannel.EMAIL, "user@example.com", null))
                .withMessage("variables must not be null");
    }

    @Test
    void copiesVariablesBeforeRendering() {
        PlaceholderRenderer renderer = new PlaceholderRenderer();
        TemplatedNotificationService service = new TemplatedNotificationService(
                new NotificationService(List.of(new RecordingNotificationSender(NotificationChannel.EMAIL))),
                code -> Optional.of(new NotificationTemplate(null, "Hello {{name}}")),
                renderer);
        Map<String, String> variables = new HashMap<>();
        variables.put("name", "Alice");

        service.send("welcome-email", NotificationChannel.EMAIL, "user@example.com", variables);
        Map<String, String> renderedVariables = renderer.lastVariables;
        variables.put("name", "Mallory");

        assertThat(renderedVariables).isNotSameAs(variables).containsExactly(entry("name", "Alice"));
    }

    private static TemplateStore neverConsultedStore() {
        return code -> {
            throw new AssertionError("template store must not be consulted: " + code);
        };
    }

    private static final class PlaceholderRenderer implements TemplateRenderer {

        private final List<String> renderedTemplates = new ArrayList<>();
        private Map<String, String> lastVariables;

        @Override
        public String render(String template, Map<String, String> variables) {
            renderedTemplates.add(template);
            lastVariables = variables;
            String rendered = template;
            for (Map.Entry<String, String> variable : variables.entrySet()) {
                rendered = rendered.replace("{{" + variable.getKey() + "}}", variable.getValue());
            }
            return rendered;
        }
    }
}