package cn.tolim.brainid.communal.event.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.List;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.event.EventPostgresTestSupport;
import cn.tolim.brainid.communal.event.domain.WebhookSubscription;
import cn.tolim.brainid.communal.event.domain.WebhookSubscriptionStatus;
import cn.tolim.brainid.communal.event.error.EventErrorCodes;
import org.junit.jupiter.api.Test;

class WebhookSubscriptionServiceIntegrationTest extends EventPostgresTestSupport {

    private static final String URL = "https://hooks.example.com/brainid/events";

    @Test
    void registersActiveSubscriptionWithManagedKeyAndNormalizedEventTypes() {
        WebhookSubscription subscription = subscriptionService().register(
                URL, List.of(" account.updated ", "account.created", "account.created"));

        assertThat(subscription.id()).isPositive();
        assertThat(subscription.url()).isEqualTo(URL);
        assertThat(subscription.status()).isEqualTo(WebhookSubscriptionStatus.ACTIVE);
        assertThat(subscription.eventTypes()).containsExactlyInAnyOrder("account.created", "account.updated");
        assertThat(subscription.secretKeyId()).isNotBlank();
        assertThat(subscriptionService().listActiveFor("account.created"))
                .extracting(WebhookSubscription::id)
                .containsExactly(subscription.id());

        String signature = crypto().hmacSignatures().signHex(subscription.secretKeyId(), new byte[] {1, 2, 3});
        assertThat(crypto().hmacSignatures().verifyHex(subscription.secretKeyId(), new byte[] {1, 2, 3}, signature))
                .isTrue();
    }

    @Test
    void rejectsRelativeUrl() {
        assertInvalidUrl("hooks.example.com/brainid");
    }

    @Test
    void rejectsNonHttpScheme() {
        assertInvalidUrl("ftp://hooks.example.com/brainid");
        assertInvalidUrl("file:///tmp/brainid-hook");
    }

    @Test
    void rejectsUrlWithoutHost() {
        assertInvalidUrl("https:///brainid");
    }

    @Test
    void rejectsBlankUrl() {
        assertInvalidUrl(" ");
        assertInvalidUrl(null);
    }

    @Test
    void rejectsEmptyEventTypes() {
        assertInvalidEventTypes(List.of());
        assertInvalidEventTypes(null);
    }

    @Test
    void rejectsBlankEventType() {
        assertInvalidEventTypes(List.of("account.created", " "));
    }

    @Test
    void disablesSubscriptionAndRemovesItFromActiveLookups() {
        WebhookSubscriptionService service = subscriptionService();
        WebhookSubscription subscription = service.register(URL, List.of("account.created"));

        WebhookSubscription disabled = service.disable(subscription.id());

        assertThat(disabled.status()).isEqualTo(WebhookSubscriptionStatus.DISABLED);
        assertThat(service.listActiveFor("account.created")).isEmpty();
        assertThat(service.disable(subscription.id()).status()).isEqualTo(WebhookSubscriptionStatus.DISABLED);
    }

    @Test
    void rejectsDisableOfUnknownSubscription() {
        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> subscriptionService().disable(999_999L))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(EventErrorCodes.WEBHOOK_SUBSCRIPTION_NOT_FOUND))
                .withMessage("webhook subscription not found: 999999");
    }

    private void assertInvalidUrl(String url) {
        assertThatExceptionOfType(ValidationException.class)
                .isThrownBy(() -> subscriptionService().register(url, List.of("account.created")))
                .satisfies(exception -> assertThat(exception.getCode()).isEqualTo(EventErrorCodes.WEBHOOK_URL_INVALID))
                .withMessage("url must be an absolute http or https URL");
    }

    private void assertInvalidEventTypes(List<String> eventTypes) {
        assertThatExceptionOfType(ValidationException.class)
                .isThrownBy(() -> subscriptionService().register(URL, eventTypes))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(EventErrorCodes.WEBHOOK_EVENT_TYPES_INVALID));
    }
}