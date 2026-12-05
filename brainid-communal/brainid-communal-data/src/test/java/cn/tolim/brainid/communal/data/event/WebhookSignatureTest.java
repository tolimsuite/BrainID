package cn.tolim.brainid.communal.data.event;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class WebhookSignatureTest {

    private static final Instant OCCURRED_AT = Instant.parse("2026-01-05T09:00:00Z");

    private static final String SECRET = "webhook-test-secret";

    @Test
    void buildsTheCanonicalDeliveryBody() {
        String body = WebhookPayload.body(event("{\"name\":\"alice\"}"));

        assertThat(body).isEqualTo("{\"eventId\":\"event-1\",\"eventType\":\"USER_CREATED\","
                + "\"aggregate\":\"user\",\"aggregateId\":\"user-1\","
                + "\"occurredAt\":\"2026-01-05T09:00:00Z\",\"payload\":{\"name\":\"alice\"}}");
    }

    @Test
    void signsTheSameBodyWithTheSameSecretIdentically() {
        String body = WebhookPayload.body(event("{\"name\":\"alice\"}"));

        String signature = WebhookSignature.sign(SECRET, body);
        String repeated = WebhookSignature.sign(SECRET, body);

        assertThat(signature).isEqualTo(repeated);
        assertThat(signature).startsWith("sha256=");
        assertThat(signature.substring("sha256=".length()))
                .hasSize(64)
                .matches("[0-9a-f]{64}");
    }

    @Test
    void producesADifferentSignatureForADifferentSecret() {
        String body = WebhookPayload.body(event("{\"name\":\"alice\"}"));

        assertThat(WebhookSignature.sign(SECRET, body))
                .isNotEqualTo(WebhookSignature.sign(SECRET + "-other", body));
    }

    @Test
    void producesADifferentSignatureForADifferentBody() {
        String first = WebhookPayload.body(event("{\"name\":\"alice\"}"));
        String second = WebhookPayload.body(event("{\"name\":\"bob\"}"));

        assertThat(WebhookSignature.sign(SECRET, first))
                .isNotEqualTo(WebhookSignature.sign(SECRET, second));
    }

    private static EventRecord event(String payload) {
        return new EventRecord("event-1", 1L, "inst-1", null, "user-1", "alice",
                "USER_CREATED", "user", "user-1", payload, null, "0".repeat(64), OCCURRED_AT);
    }
}