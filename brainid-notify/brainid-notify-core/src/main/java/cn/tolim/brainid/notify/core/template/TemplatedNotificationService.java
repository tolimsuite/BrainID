package cn.tolim.brainid.notify.core.template;

import java.util.Map;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.notify.core.Notification;
import cn.tolim.brainid.notify.core.NotificationChannel;
import cn.tolim.brainid.notify.core.NotificationService;
import cn.tolim.brainid.notify.core.error.NotifyErrorCodes;

public final class TemplatedNotificationService {

    private final NotificationService notificationService;
    private final TemplateStore templateStore;
    private final TemplateRenderer templateRenderer;

    public TemplatedNotificationService(
            NotificationService notificationService, TemplateStore templateStore, TemplateRenderer templateRenderer) {
        this.notificationService = notificationService;
        this.templateStore = templateStore;
        this.templateRenderer = templateRenderer;
    }

    public void send(
            String templateCode,
            NotificationChannel channel,
            String recipient,
            Map<String, String> variables) {
        if (templateCode == null || templateCode.isBlank()) {
            throw new IllegalArgumentException("templateCode must not be blank");
        }
        if (variables == null) {
            throw new IllegalArgumentException("variables must not be null");
        }
        Map<String, String> renderVariables = Map.copyOf(variables);
        NotificationTemplate template = templateStore.find(templateCode)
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