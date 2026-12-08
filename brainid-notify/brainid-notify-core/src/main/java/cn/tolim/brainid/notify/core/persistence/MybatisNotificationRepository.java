package cn.tolim.brainid.notify.core.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.notify.core.Notification;
import cn.tolim.brainid.notify.core.NotificationChannel;
import cn.tolim.brainid.notify.core.model.NotificationStatus;
import cn.tolim.brainid.notify.core.model.StoredNotification;
import cn.tolim.brainid.notify.core.repository.NotificationRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.apache.ibatis.session.RowBounds;

public final class MybatisNotificationRepository implements NotificationRepository {

    private final NotificationMapper notifications;

    public MybatisNotificationRepository(NotificationMapper notifications) {
        this.notifications = notifications;
    }

    @Override
    public StoredNotification save(Notification notification) {
        NotificationEntity entity = new NotificationEntity();
        entity.setRecipient(notification.recipient());
        entity.setChannel(notification.channel().name());
        entity.setSubject(notification.subject());
        entity.setBody(notification.body());
        entity.setStatus(NotificationStatus.PENDING.name());
        notifications.insert(entity);
        return toStoredNotification(entity);
    }

    @Override
    public Optional<StoredNotification> findById(long id) {
        return Optional.ofNullable(notifications.selectById(id)).map(MybatisNotificationRepository::toStoredNotification);
    }

    @Override
    public StoredNotification markSent(long id, Instant sentAt) {
        markStatus(id, NotificationStatus.SENT, sentAt);
        return findById(id)
                .orElseThrow(() -> new IllegalStateException("notification not found: " + id));
    }

    @Override
    public void markFailed(long id) {
        markStatus(id, NotificationStatus.FAILED, null);
    }

    @Override
    public List<StoredNotification> findInbox(String recipient, int limit) {
        return notifications.selectList(
                        Wrappers.<NotificationEntity>lambdaQuery()
                                .eq(NotificationEntity::getRecipient, recipient)
                                .orderByDesc(NotificationEntity::getCreatedAt)
                                .orderByDesc(NotificationEntity::getId),
                        new RowBounds(0, limit))
                .stream()
                .map(MybatisNotificationRepository::toStoredNotification)
                .toList();
    }

    private void markStatus(long id, NotificationStatus status, Instant sentAt) {
        notifications.update(
                null,
                Wrappers.<NotificationEntity>lambdaUpdate()
                        .eq(NotificationEntity::getId, id)
                        .set(NotificationEntity::getStatus, status.name())
                        .set(NotificationEntity::getSentAt, sentAt));
    }

    private static StoredNotification toStoredNotification(NotificationEntity entity) {
        return new StoredNotification(
                entity.getId(),
                NotificationChannel.valueOf(entity.getChannel()),
                entity.getRecipient(),
                entity.getSubject(),
                entity.getBody(),
                NotificationStatus.valueOf(entity.getStatus()),
                entity.getCreatedAt(),
                entity.getSentAt());
    }
}