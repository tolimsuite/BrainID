package cn.tolim.brainid.communal.data.action;

import cn.tolim.brainid.communal.core.config.EditionConfig;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import org.junit.jupiter.api.Test;

import java.net.http.HttpTimeoutException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class ActionHttpMergeTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef";

    private static final String ENDPOINT = "https://hooks.example.com/enrich";

    private static final Instant NOW = Instant.parse("2026-02-03T04:05:06Z");

    private static final long NOW_EPOCH_SECONDS = NOW.getEpochSecond();

    private final FakeActionRepository repository = new FakeActionRepository();

    private final ActionService actionService = new ActionService(repository,
            mock(AppsService.class), new EditionConfig("enterprise"));

    private final RecordingActionHttpTransport transport = new RecordingActionHttpTransport();

    private final ActionHttpHookService hooks = new ActionHttpHookService(actionService, transport,
            Clock.fixed(NOW, ZoneOffset.UTC), true, true);

    @Test
    void mergesResponseClaimsIntoTheClaimsMap() {
        repository.add(httpAction("h1", ENDPOINT, 0));
        transport.respondWith(new ActionHttpResult(200, "{\"department\":\"Engineering\",\"level\":7}"));

        assertThat(preTokenClaims()).containsExactly(Map.entry("department", "Engineering"),
                Map.entry("level", 7));
    }

    @Test
    void skipsReservedClaimsAndClaimsThatAlreadyExist() {
        repository.add(httpAction("h1", ENDPOINT, 0));
        transport.respondWith(new ActionHttpResult(200,
                "{\"sub\":\"attacker\",\"institution\":\"attacker\",\"department\":\"Engineering\"}"));

        assertThat(preTokenClaims()).containsExactly(
                Map.entry("department", "Engineering"));
    }

    @Test
    void runsEarlierActionsFirstAndSkipsDuplicates() {
        repository.add(httpAction("late", ENDPOINT, 2));
        repository.add(httpAction("early", ENDPOINT, 1));
        transport.respondWith(new ActionHttpResult(200, "{\"department\":\"Engineering\"}"));

        assertThat(preTokenClaims()).containsExactly(
                Map.entry("department", "Engineering"));
        assertThat(transport.requests()).hasSize(2);
    }

    @Test
    void signsTheRequestWithTheStoredSecret() {
        repository.add(httpAction("h1", ENDPOINT, 0));
        transport.respondWith(new ActionHttpResult(200, "{}"));
        ActionHttpPayload payload = ActionHttpPayloadTest.payload();

        hooks.preTokenClaims("inst-1", "client-1", payload);

        RecordingActionHttpTransport.Request request = transport.requests().getFirst();
        assertThat(request.endpoint()).isEqualTo(ENDPOINT);
        assertThat(request.header("Content-Type")).isEqualTo("application/json");
        assertThat(request.header("X-BrainID-Action")).isEqualTo("enrich");
        assertThat(request.header("X-BrainID-Timestamp")).isEqualTo(Long.toString(NOW_EPOCH_SECONDS));
        assertThat(request.header("X-BrainID-Signature"))
                .isEqualTo(payload.signature(SECRET, NOW_EPOCH_SECONDS));
        assertThat(request.body()).isEqualTo(payload.body());
    }

    @Test
    void failsWhenTheEndpointReturnsANonSuccessStatus() {
        repository.add(httpAction("h1", ENDPOINT, 0));
        transport.respondWith(new ActionHttpResult(500, "{}"));

        assertHookFailed();
    }

    @Test
    void failsWhenTheEndpointTimesOut() {
        repository.add(httpAction("h1", ENDPOINT, 0));
        transport.failWith(new HttpTimeoutException("request timed out"));

        assertHookFailed();
    }

    @Test
    void failsWhenTheEndpointIsInternal() {
        repository.add(httpAction("h1", "http://10.1.2.3/enrich", 0));
        transport.respondWith(new ActionHttpResult(200, "{}"));
        ActionHttpHookService strict = new ActionHttpHookService(actionService, transport,
                Clock.fixed(NOW, ZoneOffset.UTC), true, false);

        assertThatThrownBy(() -> strict.preTokenClaims("inst-1", "client-1",
                ActionHttpPayloadTest.payload()))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("ACTION_HOOK_FAILED"));
        assertThat(transport.requests()).isEmpty();
    }

    @Test
    void failsWhenTheResponseIsNotAJsonObject() {
        repository.add(httpAction("h1", ENDPOINT, 0));
        transport.respondWith(new ActionHttpResult(200, "[1,2]"));

        assertHookFailed();
    }

    @Test
    void skipsEveryHookWhenHttpActionsAreDisabled() {
        repository.add(httpAction("h1", ENDPOINT, 0));
        transport.respondWith(new ActionHttpResult(200, "{\"department\":\"Engineering\"}"));
        ActionHttpHookService disabled = new ActionHttpHookService(actionService, transport,
                Clock.fixed(NOW, ZoneOffset.UTC), false, false);

        assertThat(disabled.preTokenClaims("inst-1", "client-1",
                ActionHttpPayloadTest.payload())).isEmpty();
        assertThat(transport.requests()).isEmpty();
    }

    private Map<String, Object> preTokenClaims() {
        return hooks.preTokenClaims("inst-1", "client-1", ActionHttpPayloadTest.payload());
    }

    private void assertHookFailed() {
        assertThatThrownBy(this::preTokenClaims)
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("ACTION_HOOK_FAILED"));
    }

    private static ActionDefinition httpAction(String id, String endpoint, int sortIndex) {
        return FakeActionRepository.httpPreToken(id, null, "enrich", endpoint, SECRET, true,
                sortIndex);
    }
}