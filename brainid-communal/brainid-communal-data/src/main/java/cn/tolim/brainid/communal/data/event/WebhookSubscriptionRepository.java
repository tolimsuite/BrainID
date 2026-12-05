package cn.tolim.brainid.communal.data.event;

import java.util.List;

public interface WebhookSubscriptionRepository {

    void insert(WebhookSubscription subscription);

    WebhookSubscription findById(String instId, String id);

    boolean update(WebhookSubscription subscription);

    boolean delete(String instId, String id);

    List<WebhookSubscription> page(String instId, int limit, int offset);

    long count(String instId);

    List<WebhookSubscription> active(String instId);
}