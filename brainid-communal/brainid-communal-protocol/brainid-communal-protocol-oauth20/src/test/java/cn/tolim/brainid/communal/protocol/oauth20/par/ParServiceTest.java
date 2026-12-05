package cn.tolim.brainid.communal.protocol.oauth20.par;

import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidRequestException;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.RedirectMismatchException;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.UnsupportedResponseTypeException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ParServiceTest {

    private static final String CLIENT_ID = "client-1";

    private static final String REDIRECT_URI = "https://client.example/callback";

    private static final Instant START = Instant.parse("2026-01-01T00:00:00Z");

    private InMemoryParRepository repository;
    private MutableClock clock;
    private ClientDetails client;
    private ParService service;

    @BeforeEach
    void setUp() {
        repository = new InMemoryParRepository();
        clock = new MutableClock(START);
        client = mock(ClientDetails.class);
        when(client.getClientId()).thenReturn(CLIENT_ID);
        when(client.getInstId()).thenReturn("inst-1");
        when(client.getScope()).thenReturn(Set.of("openid", "profile"));
        when(client.getRegisteredRedirectUri()).thenReturn(Set.of(REDIRECT_URI));
        service = new ParService(repository, clock);
    }

    @Test
    void pushedRequestIsConsumedOnlyAfterAuthorization() {
        ParViews.Pushed pushed = service.push(client, parameters());

        Map<String, String> resolved = service.resolve(pushed.requestUri(), CLIENT_ID);

        assertThat(resolved)
                .containsEntry("client_id", CLIENT_ID)
                .containsEntry("response_type", "code")
                .containsEntry("redirect_uri", REDIRECT_URI);
        assertThat(service.resolve(pushed.requestUri(), CLIENT_ID)).isEqualTo(resolved);
        service.markConsumed(pushed.requestUri());
        assertThatThrownBy(() -> service.resolve(pushed.requestUri(), CLIENT_ID))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("already been used");
    }

    @Test
    void expiredRequestUriIsRejected() {
        ParViews.Pushed pushed = service.push(client, parameters());
        clock.advance(Duration.ofSeconds(ParService.REQUEST_LIFETIME_SECONDS + 1));

        assertThatThrownBy(() -> service.resolve(pushed.requestUri(), CLIENT_ID))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void requestUriOfAnotherClientIsRejectedAndNotConsumed() {
        ParViews.Pushed pushed = service.push(client, parameters());

        assertThatThrownBy(() -> service.resolve(pushed.requestUri(), "client-2"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("another client");
        assertThat(repository.findByRequestUri(pushed.requestUri()).orElseThrow().consumed()).isFalse();
    }

    @Test
    void pushRejectsUnregisteredRedirectUri() {
        Map<String, String> parameters = new LinkedHashMap<>(parameters());
        parameters.put("redirect_uri", "https://attacker.example/callback");

        assertThatThrownBy(() -> service.push(client, parameters))
                .isInstanceOf(RedirectMismatchException.class);
    }

    @Test
    void pushRejectsUnsupportedResponseType() {
        Map<String, String> parameters = new LinkedHashMap<>(parameters());
        parameters.put("response_type", "unknown");

        assertThatThrownBy(() -> service.push(client, parameters))
                .isInstanceOf(UnsupportedResponseTypeException.class);
    }

    @Test
    void unknownRequestUriIsRejected() {
        assertThatThrownBy(() -> service.resolve("urn:ietf:params:oauth:request_uri:missing", CLIENT_ID))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("unknown");
    }

    private Map<String, String> parameters() {
        Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put("response_type", "code");
        parameters.put("redirect_uri", REDIRECT_URI);
        parameters.put("scope", "openid");
        parameters.put("state", "state-1");
        return parameters;
    }

    private static final class MutableClock extends Clock {

        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        private void advance(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }

    private static final class InMemoryParRepository implements ParRepository {

        private final Map<String, ParEntry> entries = new LinkedHashMap<>();

        @Override
        public void insert(ParEntry entry) {
            entries.put(entry.id(), entry);
        }

        @Override
        public Optional<ParEntry> findByRequestUri(String requestUri) {
            return entries.values().stream()
                    .filter(entry -> entry.requestUri().equals(requestUri))
                    .findFirst();
        }

        @Override
        public boolean markConsumed(String id) {
            ParEntry entry = entries.get(id);
            if (entry == null || entry.consumed()) {
                return false;
            }
            entries.put(id, new ParEntry(
                    entry.id(),
                    entry.instId(),
                    entry.clientId(),
                    entry.requestUri(),
                    entry.parameters(),
                    entry.expiresAt(),
                    true,
                    entry.createdDate()));
            return true;
        }
    }
}