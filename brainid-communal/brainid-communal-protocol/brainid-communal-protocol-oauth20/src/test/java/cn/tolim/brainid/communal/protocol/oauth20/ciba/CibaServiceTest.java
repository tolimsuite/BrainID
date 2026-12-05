package cn.tolim.brainid.communal.protocol.oauth20.ciba;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.protocol.oauth20.common.AuthorizationState;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.ExpiredTokenException;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidGrantException;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.UnauthorizedClientException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CibaServiceTest {

    private static final String CLIENT_ID = "client-1";

    private static final Instant START = Instant.parse("2026-01-01T00:00:00Z");

    private InMemoryCibaRepository repository;
    private MutableClock clock;
    private UserInfoService userInfoService;
    private ClientDetails client;
    private CibaService service;

    @BeforeEach
    void setUp() {
        repository = new InMemoryCibaRepository();
        clock = new MutableClock(START);
        userInfoService = mock(UserInfoService.class);
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setInstId("inst-1");
        when(userInfoService.findByUsernameAndInstId("alice", "inst-1")).thenReturn(user);

        client = mock(ClientDetails.class);
        when(client.getClientId()).thenReturn(CLIENT_ID);
        when(client.getInstId()).thenReturn("inst-1");
        when(client.getScope()).thenReturn(Set.of("openid", "profile"));
        when(client.getAuthorizedGrantTypes())
                .thenReturn(Set.of(OAuth2Constants.PARAMETER.GRANT_TYPE_CIBA));
        service = new CibaService(repository, userInfoService, clock);
    }

    @Test
    void authenticateRequiresScopeHint() {
        assertThatThrownBy(() -> service.authenticate(client, "alice", Set.of(), null))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("scope hint");
    }

    @Test
    void authenticateRequiresLoginHint() {
        assertThatThrownBy(() -> service.authenticate(client, " ", Set.of("openid"), null))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("login hint");
    }

    @Test
    void authenticateRejectsClientWithoutCibaGrant() {
        ClientDetails other = mock(ClientDetails.class);
        when(other.getClientId()).thenReturn("client-2");
        when(other.getScope()).thenReturn(Set.of("openid"));
        when(other.getAuthorizedGrantTypes()).thenReturn(Set.of("authorization_code"));

        assertThatThrownBy(() -> service.authenticate(other, "alice", Set.of("openid"), null))
                .isInstanceOf(UnauthorizedClientException.class);
    }

    @Test
    void authenticateRejectsUnknownLoginHint() {
        assertThatThrownBy(() -> service.authenticate(client, "bob", Set.of("openid"), null))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("login hint");
    }

    @Test
    void approvedRequestIssuesOnceForTheResolvedUser() {
        CibaViews.Backchannel backchannel = service.authenticate(
                client, "alice", Set.of("openid"), "42");
        service.decide("user-1", backchannel.authReqId(), true);

        CibaViews.Approved approved = service.poll(CLIENT_ID, backchannel.authReqId());

        assertThat(approved.userId()).isEqualTo("user-1");
        assertThat(approved.scopes()).containsExactly("openid");
        assertThatThrownBy(() -> service.poll(CLIENT_ID, backchannel.authReqId()))
                .isInstanceOf(InvalidGrantException.class);
    }

    @Test
    void expiredRequestIsRejected() {
        CibaViews.Backchannel backchannel = service.authenticate(
                client, "alice", Set.of("openid"), null);
        clock.advance(Duration.ofSeconds(CibaService.REQUEST_LIFETIME_SECONDS + 1));

        assertThatThrownBy(() -> service.poll(CLIENT_ID, backchannel.authReqId()))
                .isInstanceOf(ExpiredTokenException.class);

        CibaRequest stored = repository.findByAuthReqId(backchannel.authReqId()).orElseThrow();
        assertThat(stored.status()).isEqualTo(AuthorizationState.EXPIRED);
    }

    @Test
    void decideForAnotherUserIsRejected() {
        CibaViews.Backchannel backchannel = service.authenticate(
                client, "alice", Set.of("openid"), null);

        assertThatThrownBy(() -> service.decide("user-2", backchannel.authReqId(), true))
                .hasMessageContaining("No CIBA request");
    }

    @Test
    void pendingRequestsListTheResolvedUserOnly() {
        service.authenticate(client, "alice", Set.of("openid", "profile"), "42");

        CibaViews.PendingPage page = service.pending("user-1", 0, 20);

        assertThat(page.items())
                .extracting(CibaViews.Approval::clientId, CibaViews.Approval::bindingMessage)
                .containsExactly(tuple(CLIENT_ID, "42"));
        assertThat(service.pending("user-2", 0, 20).items()).isEmpty();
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

    private static final class InMemoryCibaRepository implements CibaRepository {

        private final Map<String, CibaRequest> entries = new LinkedHashMap<>();

        @Override
        public void insert(CibaRequest cibaRequest) {
            entries.put(cibaRequest.id(), cibaRequest);
        }

        @Override
        public Optional<CibaRequest> findByAuthReqId(String authReqId) {
            return entries.values().stream()
                    .filter(entry -> entry.authReqId().equals(authReqId))
                    .findFirst();
        }

        @Override
        public List<CibaRequest> findPendingByUserId(String userId) {
            List<CibaRequest> pending = new ArrayList<>();
            for (CibaRequest entry : entries.values()) {
                if (userId.equals(entry.userId()) && entry.status() == AuthorizationState.PENDING) {
                    pending.add(entry);
                }
            }
            return pending;
        }

        @Override
        public boolean markApproved(String id, String userId) {
            return transition(id, AuthorizationState.PENDING, AuthorizationState.APPROVED, userId);
        }

        @Override
        public boolean markDenied(String id) {
            return transition(id, AuthorizationState.PENDING, AuthorizationState.DENIED, null);
        }

        @Override
        public boolean markConsumed(String id) {
            return transition(id, AuthorizationState.APPROVED, AuthorizationState.CONSUMED, null);
        }

        @Override
        public boolean markExpired(String id) {
            CibaRequest entry = entries.get(id);
            if (entry == null
                    || (entry.status() != AuthorizationState.PENDING
                    && entry.status() != AuthorizationState.APPROVED)) {
                return false;
            }
            entries.put(id, withStatus(entry, AuthorizationState.EXPIRED, entry.userId()));
            return true;
        }

        @Override
        public void updatePoll(String id, Instant lastPoll, int intervalSeconds) {
            CibaRequest entry = entries.get(id);
            entries.put(id, new CibaRequest(
                    entry.id(),
                    entry.instId(),
                    entry.clientId(),
                    entry.authReqId(),
                    entry.userId(),
                    entry.scope(),
                    entry.bindingMessage(),
                    entry.status(),
                    intervalSeconds,
                    entry.expiresAt(),
                    lastPoll,
                    entry.createdDate()));
        }

        private boolean transition(String id, AuthorizationState from, AuthorizationState to, String userId) {
            CibaRequest entry = entries.get(id);
            if (entry == null || entry.status() != from) {
                return false;
            }
            entries.put(id, withStatus(entry, to, userId == null ? entry.userId() : userId));
            return true;
        }

        private static CibaRequest withStatus(CibaRequest entry, AuthorizationState status, String userId) {
            return new CibaRequest(
                    entry.id(),
                    entry.instId(),
                    entry.clientId(),
                    entry.authReqId(),
                    userId,
                    entry.scope(),
                    entry.bindingMessage(),
                    status,
                    entry.intervalSeconds(),
                    entry.expiresAt(),
                    entry.lastPoll(),
                    entry.createdDate());
        }
    }
}