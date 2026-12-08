package cn.tolim.brainid.communal.event.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;

import cn.tolim.brainid.communal.event.EventPostgresTestSupport;
import cn.tolim.brainid.communal.event.domain.WebhookSubscription;
import cn.tolim.brainid.communal.event.domain.WebhookSubscriptionStatus;
import org.junit.jupiter.api.Test;

class MybatisWebhookSubscriptionRepositoryIntegrationTest extends EventPostgresTestSupport {

    @Test
    void createsActiveSubscriptionAndRoundTripsEventTypes() {
        WebhookSubscription created = subscriptions.create(
                "https://hooks.example.com/brainid",
                "key-1",
                List.of("account.created", "account.updated"),
                NOW);

        assertThat(created.id()).isPositive();
        assertThat(created.url()).isEqualTo("https://hooks.example.com/brainid");
        assertThat(created.secretKeyId()).isEqualTo("key-1");
        assertThat(created.eventTypes()).containsExactlyInAnyOrder("account.created", "account.updated");
        assertThat(created.status()).isEqualTo(WebhookSubscriptionStatus.ACTIVE);
        assertThat(created.createdAt()).isEqualTo(NOW);
        assertThat(created.updatedAt()).isEqualTo(NOW);
        assertThat(created.version()).isZero();

        WebhookSubscription loaded = subscriptions.find(created.id()).orElseThrow();
        assertThat(loaded.eventTypes()).isEqualTo(created.eventTypes());
        assertThat(loaded.status()).isEqualTo(WebhookSubscriptionStatus.ACTIVE);
    }

    @Test
    void listsOnlyActiveSubscriptionsForTheGivenEventType() {
        WebhookSubscription both = subscriptions.create(
                "https://hooks.example.com/a", "key-a", List.of("account.created", "account.disabled"), NOW);
        WebhookSubscription single = subscriptions.create(
                "https://hooks.example.com/b", "key-b", List.of("account.created"), NOW);
        WebhookSubscription disabled = subscriptions.create(
                "https://hooks.example.com/c", "key-c", List.of("account.created"), NOW);
        subscriptions.disable(disabled.id(), NOW);

        assertThat(subscriptions.listActiveFor("account.created"))
                .extracting(WebhookSubscription::id)
                .containsExactly(both.id(), single.id());
        assertThat(subscriptions.listActiveFor("account.disabled"))
                .extracting(WebhookSubscription::id)
                .containsExactly(both.id());
        assertThat(subscriptions.listActiveFor("account.missing")).isEmpty();
    }

    @Test
    void disablesActiveSubscriptionOnlyOnce() {
        WebhookSubscription created = subscriptions.create(
                "https://hooks.example.com/brainid", "key-1", List.of("account.created"), NOW);

        assertThat(subscriptions.disable(created.id(), NOW.plusSeconds(5))).isTrue();
        assertThat(subscriptions.disable(created.id(), NOW.plusSeconds(6))).isFalse();

        WebhookSubscription reversed = subscriptions.find(created.id()).orElseThrow();
        assertThat(reversed.status()).isEqualTo(WebhookSubscriptionStatus.DISABLED);
        assertThat(reversed.version()).isEqualTo(1);
        assertThat(reversed.updatedAt()).isEqualTo(NOW.plusSeconds(5));
        assertThat(subscriptions.listActiveFor("account.created")).isEmpty();
    }

    @Test
    void returnsEmptyForUnknownSubscriptionId() {
        assertThat(subscriptions.find(999_999L)).isEmpty();
        assertThat(subscriptions.disable(999_999L, Instant.parse("2026-05-01T09:00:00Z"))).isFalse();
    }
}