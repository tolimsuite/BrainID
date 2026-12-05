package cn.tolim.brainid.communal.data.notification;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

@Service
public class NotificationTemplateService {

    private final NotificationTemplateStore templateStore;

    public NotificationTemplateService(NotificationTemplateStore templateStore) {
        this.templateStore = templateStore;
    }

    public NotificationTemplate create(String instId, String code, String channel, String locale,
                                       String subject, String body, int status, String createdBy) {
        NotificationChannel notificationChannel = requireChannel(channel);
        if (templateStore.exists(instId, code, notificationChannel, locale, null)) {
            throw new ConflictException(
                    "NOTIFICATION_TEMPLATE_DUPLICATE",
                    "A notification template already exists for code " + code
                            + ", channel " + notificationChannel + " and locale " + locale);
        }
        String id = WebContext.genId();
        templateStore.insert(new NotificationTemplate(id, instId, code, notificationChannel,
                locale, subject, body, status, createdBy, null));
        return find(id, instId);
    }

    public NotificationTemplate update(String id, String instId, String code, String channel,
                                       String locale, String subject, String body, int status) {
        find(id, instId);
        NotificationChannel notificationChannel = requireChannel(channel);
        if (templateStore.exists(instId, code, notificationChannel, locale, id)) {
            throw new ConflictException(
                    "NOTIFICATION_TEMPLATE_DUPLICATE",
                    "A notification template already exists for code " + code
                            + ", channel " + notificationChannel + " and locale " + locale);
        }
        boolean updated = templateStore.update(new NotificationTemplate(id, instId, code,
                notificationChannel, locale, subject, body, status, null, null));
        if (!updated) {
            throw new NotFoundException("NOTIFICATION_TEMPLATE_NOT_FOUND",
                    "Notification template was not found");
        }
        return find(id, instId);
    }

    public void delete(String id, String instId) {
        if (!templateStore.delete(id, instId)) {
            throw new NotFoundException("NOTIFICATION_TEMPLATE_NOT_FOUND",
                    "Notification template was not found");
        }
    }

    public NotificationTemplate find(String id, String instId) {
        return templateStore.find(id, instId)
                .orElseThrow(() -> new NotFoundException("NOTIFICATION_TEMPLATE_NOT_FOUND",
                        "Notification template was not found"));
    }

    public List<NotificationTemplate> page(String instId, String code, int offset, int limit) {
        return templateStore.page(instId, code, offset, limit);
    }

    public long count(String instId, String code) {
        return templateStore.count(instId, code);
    }

    private NotificationChannel requireChannel(String channel) {
        if (channel == null) {
            throw new ValidationException("NOTIFICATION_CHANNEL_INVALID",
                    "Notification channel must not be blank");
        }
        try {
            return NotificationChannel.valueOf(channel.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("NOTIFICATION_CHANNEL_INVALID",
                    "Notification channel is not supported: " + channel, exception);
        }
    }
}