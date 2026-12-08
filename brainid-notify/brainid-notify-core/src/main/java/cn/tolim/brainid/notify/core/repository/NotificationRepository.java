package cn.tolim.brainid.notify.core.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.notify.core.Notification;
import cn.tolim.brainid.notify.core.model.StoredNotification;

public interface NotificationRepository {

    StoredNotification save(Notification notification);

    Optional<StoredNotification> findById(long id);

    StoredNotification markSent(long id, Instant sentAt);

    void markFailed(long id);

    List<StoredNotification> findInbox(String recipient, int limit);
}