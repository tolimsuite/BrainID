package cn.tolim.brainid.notify.core.template;

import java.util.Locale;
import java.util.Map;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.notify.core.Notification;
import cn.tolim.brainid.notify.core.NotificationChannel;
import cn.tolim.brainid.notify.core.NotificationService;
import cn.tolim.brainid.notify.core.error.NotifyErrorCodes;

public final class LocalizedTemplatedNotificationService {

    private final NotificationService notificationService;
    private final TemplateProvider templateProvider;
    private final TemplateRenderer templateRenderer;

    public LocalizedTemplatedNotificationService(
            NotificationService notificationService, TemplateProvider templateProvider, TemplateRenderer templateRenderer) {
        this.notificationService = notificationService;
        this.templateProvider = templateProvider;
        this.templateRenderer = templateRenderer;
    }

    public void send(
            String templateCode,
            NotificationChannel channel,
            String recipient,
            Locale locale,
            Map<String, String> variables) {
        if (templateCode == null || templateCode.isBlank()) {
            throw new IllegalArgumentException("templateCode must not be blank");
        }
        if (variables == null) {
            throw new IllegalArgumentException("variables must not be null");
        }
        Map<String, String> renderVariables = Map.copyOf(variables);
        NotificationTemplate template = templateProvider.find(templateCode, locale)
                .orElseThrow(() -> new NotFoundException(
                        NotifyErrorCodes.NOTIFICATION_TEMPLATE_NOT_FOUND,
                        "notification template not found: " + templateCode));
        String subject = template.subject() == null
                ? null
                : templateRenderer.render(template.subject(), renderVariables);
        String body = templateRenderer.render(template.body(), renderVariables);
        notificationService.send(new Notification(channel, recipient, subject, body));
    }
}