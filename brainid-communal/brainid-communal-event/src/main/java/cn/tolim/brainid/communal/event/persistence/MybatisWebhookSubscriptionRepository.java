package cn.tolim.brainid.communal.event.persistence;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.communal.event.domain.WebhookSubscription;
import cn.tolim.brainid.communal.event.domain.WebhookSubscriptionStatus;
import cn.tolim.brainid.communal.event.repository.WebhookSubscriptionRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;

public final class MybatisWebhookSubscriptionRepository implements WebhookSubscriptionRepository {

    private final WebhookSubscriptionMapper subscriptions;

    public MybatisWebhookSubscriptionRepository(WebhookSubscriptionMapper subscriptions) {
        this.subscriptions = subscriptions;
    }

    @Override
    public WebhookSubscription create(String url, String secretKeyId, List<String> eventTypes, Instant createdAt) {
        WebhookSubscriptionEntity entity = new WebhookSubscriptionEntity();
        entity.setUrl(url);
        entity.setSecretKeyId(secretKeyId);
        entity.setEventTypes(eventTypes);
        entity.setStatus(WebhookSubscriptionStatus.ACTIVE.name());
        entity.setCreatedAt(createdAt);
        entity.setUpdatedAt(createdAt);
        subscriptions.insert(entity);
        return toSubscription(entity);
    }

    @Override
    public Optional<WebhookSubscription> find(long id) {
        return Optional.ofNullable(subscriptions.selectById(id))
                .map(MybatisWebhookSubscriptionRepository::toSubscription);
    }

    @Override
    public List<WebhookSubscription> listActiveFor(String eventType) {
        return subscriptions.selectList(Wrappers.<WebhookSubscriptionEntity>lambdaQuery()
                        .eq(WebhookSubscriptionEntity::getStatus, WebhookSubscriptionStatus.ACTIVE.name())
                        .apply("event_types @> jsonb_build_array({0}::text)", eventType)
                        .orderByAsc(WebhookSubscriptionEntity::getId))
                .stream()
                .map(MybatisWebhookSubscriptionRepository::toSubscription)
                .toList();
    }

    @Override
    public boolean disable(long id, Instant disabledAt) {
        return subscriptions.disable(id, disabledAt) == 1;
    }

    private static WebhookSubscription toSubscription(WebhookSubscriptionEntity entity) {
        return new WebhookSubscription(
                entity.getId(),
                entity.getUrl(),
                entity.getSecretKeyId(),
                new LinkedHashSet<>(entity.getEventTypes()),
                WebhookSubscriptionStatus.valueOf(entity.getStatus()),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getVersion());
    }
}