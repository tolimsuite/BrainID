package cn.tolim.brainid.communal.data.notification;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
public class NotificationService {

    private static final Logger _logger = LoggerFactory.getLogger(NotificationService.class);

    static final String STATUS_SENT = "SENT";
    static final String STATUS_FAILED = "FAILED";
    static final int STATUS_ENABLED = 1;
    private static final int MAX_ERROR_LENGTH = 1000;

    private final NotificationLogStore logStore;
    private final List<NotificationSender> senders;
    private final TemplateRenderer templateRenderer = new TemplateRenderer();

    public NotificationService(NotificationLogStore logStore, List<NotificationSender> senders) {
        this.logStore = logStore;
        this.senders = senders;
    }

    public NotificationLog send(NotificationTemplate template, String recipient,
                                Map<String, String> variables) {
        if (template.status() != STATUS_ENABLED) {
            throw new ValidationException("NOTIFICATION_TEMPLATE_DISABLED",
                    "Notification template " + template.code() + " is disabled");
        }
        String subject = template.subject() == null
                ? null : templateRenderer.render(template.subject(), variables);
        String body = templateRenderer.render(template.body(), variables);
        NotificationSender sender = senderFor(template.channel());
        Instant now = Instant.now();
        String logId = WebContext.genId();
        try {
            sender.send(template.instId(), recipient, subject, body);
        } catch (NotificationDeliveryException exception) {
            logStore.insert(new NotificationLog(logId, template.instId(), template.channel(),
                    recipient, template.code(), STATUS_FAILED,
                    truncate(exception.getMessage()), now));
            _logger.info("Notification delivery failed: channel={}, template={}, code={}",
                    template.channel(), template.code(), exception.getCode());
            throw new ValidationException(exception.getCode(), exception.getMessage(), exception);
        }
        NotificationLog sent = new NotificationLog(logId, template.instId(), template.channel(),
                recipient, template.code(), STATUS_SENT, null, now);
        logStore.insert(sent);
        _logger.debug("Notification dispatched: channel={}, template={}",
                template.channel(), template.code());
        return sent;
    }

    private NotificationSender senderFor(NotificationChannel channel) {
        return senders.stream()
                .filter(sender -> sender.channel() == channel)
                .findFirst()
                .orElseThrow(() -> new ValidationException(
                        channel.name() + "_PROVIDER_UNAVAILABLE",
                        "No " + channel + " notification provider is configured"));
    }

    private static String truncate(String message) {
        if (message == null || message.length() <= MAX_ERROR_LENGTH) {
            return message;
        }
        return message.substring(0, MAX_ERROR_LENGTH);
    }
}