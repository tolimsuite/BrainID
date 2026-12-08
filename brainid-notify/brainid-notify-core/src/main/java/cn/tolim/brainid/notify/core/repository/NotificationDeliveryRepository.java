package cn.tolim.brainid.notify.core.repository;

import java.time.Instant;
import java.util.List;

import cn.tolim.brainid.notify.core.model.NotificationDelivery;
import cn.tolim.brainid.notify.core.model.NotificationDeliveryDraft;

public interface NotificationDeliveryRepository {

    NotificationDelivery append(NotificationDeliveryDraft draft);

    List<NotificationDelivery> findDue(Instant now, int maxAttempts);

    void update(NotificationDelivery delivery);
}