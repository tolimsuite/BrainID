package cn.tolim.brainid.notify.core.persistence;

import java.time.Instant;
import java.util.List;

import cn.tolim.brainid.notify.core.NotificationChannel;
import cn.tolim.brainid.notify.core.model.DeliveryStatus;
import cn.tolim.brainid.notify.core.model.NotificationDelivery;
import cn.tolim.brainid.notify.core.model.NotificationDeliveryDraft;
import cn.tolim.brainid.notify.core.repository.NotificationDeliveryRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;

public final class MybatisNotificationDeliveryRepository implements NotificationDeliveryRepository {

    private final NotificationDeliveryMapper deliveries;

    public MybatisNotificationDeliveryRepository(NotificationDeliveryMapper deliveries) {
        this.deliveries = deliveries;
    }

    @Override
    public NotificationDelivery append(NotificationDeliveryDraft draft) {
        NotificationDeliveryEntity entity = new NotificationDeliveryEntity();
        entity.setNotificationId(draft.notificationId());
        entity.setChannel(draft.channel().name());
        entity.setRecipient(draft.recipient());
        entity.setStatus(draft.status().name());
        entity.setAttempts(draft.attempts());
        entity.setLastError(draft.lastError());
        entity.setNextAttemptAt(draft.nextAttemptAt());
        entity.setCreatedAt(draft.createdAt());
        entity.setUpdatedAt(draft.createdAt());
        deliveries.insert(entity);
        return toDelivery(entity);
    }

    @Override
    public List<NotificationDelivery> findDue(Instant now, int maxAttempts) {
        return deliveries.selectList(
                        Wrappers.<NotificationDeliveryEntity>lambdaQuery()
                                .eq(NotificationDeliveryEntity::getStatus, DeliveryStatus.RETRYING.name())
                                .le(NotificationDeliveryEntity::getNextAttemptAt, now)
                                .lt(NotificationDeliveryEntity::getAttempts, maxAttempts)
                                .orderByAsc(NotificationDeliveryEntity::getNextAttemptAt)
                                .orderByAsc(NotificationDeliveryEntity::getId))
                .stream()
                .map(MybatisNotificationDeliveryRepository::toDelivery)
                .toList();
    }

    @Override
    public void update(NotificationDelivery delivery) {
        deliveries.update(
                null,
                Wrappers.<NotificationDeliveryEntity>lambdaUpdate()
                        .eq(NotificationDeliveryEntity::getId, delivery.id())
                        .set(NotificationDeliveryEntity::getStatus, delivery.status().name())
                        .set(NotificationDeliveryEntity::getAttempts, delivery.attempts())
                        .set(NotificationDeliveryEntity::getLastError, delivery.lastError())
                        .set(NotificationDeliveryEntity::getNextAttemptAt, delivery.nextAttemptAt())
                        .set(NotificationDeliveryEntity::getUpdatedAt, delivery.updatedAt()));
    }

    private static NotificationDelivery toDelivery(NotificationDeliveryEntity entity) {
        return new NotificationDelivery(
                entity.getId(),
                entity.getNotificationId(),
                NotificationChannel.valueOf(entity.getChannel()),
                entity.getRecipient(),
                DeliveryStatus.valueOf(entity.getStatus()),
                entity.getAttempts(),
                entity.getLastError(),
                entity.getNextAttemptAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}