package cn.tolim.brainid.communal.protocol.oauth20.device;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.crypto.password.DigestUtils;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.protocol.oauth20.common.AuthorizationState;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.AuthorizationPendingException;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.ExpiredTokenException;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidGrantException;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.SlowDownException;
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

class DeviceCodeServiceTest {

    private static final String CLIENT_ID = "client-1";

    private static final Instant START = Instant.parse("2026-01-01T00:00:00Z");

    private InMemoryDeviceCodeRepository repository;
    private MutableClock clock;
    private ClientDetails client;
    private DeviceCodeService service;

    @BeforeEach
    void setUp() {
        repository = new InMemoryDeviceCodeRepository();
        clock = new MutableClock(START);
        client = mock(ClientDetails.class);
        when(client.getClientId()).thenReturn(CLIENT_ID);
        when(client.getInstId()).thenReturn("inst-1");
        when(client.getScope()).thenReturn(Set.of("openid", "profile"));
        when(client.getAuthorizedGrantTypes())
                .thenReturn(Set.of(OAuth2Constants.PARAMETER.GRANT_TYPE_DEVICE_CODE));
        service = new DeviceCodeService(repository, clock);
    }

    @Test
    void normalizeUserCodeRemovesSeparatorsAndUppercases() {
        assertThat(DeviceCodeService.normalizeUserCode("bczd-fghj")).isEqualTo("BCZDFGHJ");
        assertThat(DeviceCodeService.normalizeUserCode(" bdfg hjkm ")).isEqualTo("BDFGHJKM");
    }

    @Test
    void grantStoresHashedCodesAndNeverThePlainValues() {
        DeviceViews.Authorization authorization = service.grant(client, Set.of("openid"));

        DeviceCode stored = repository.findByDeviceCodeHash(
                DigestUtils.sha256Hex(authorization.deviceCode())).orElseThrow();
        assertThat(stored.deviceCodeHash()).isNotEqualTo(authorization.deviceCode());
        assertThat(stored.userCodeHash())
                .isEqualTo(DigestUtils.sha256Hex(
                        DeviceCodeService.normalizeUserCode(authorization.userCode())));
        assertThat(authorization.userCode()).hasSize(8);
        assertThat(stored.status()).isEqualTo(AuthorizationState.PENDING);
        assertThat(stored.scope()).isEqualTo("openid");
    }

    @Test
    void pendingPollReportsPendingThenSlowDown() {
        DeviceViews.Authorization authorization = service.grant(client, Set.of("openid"));

        assertThatThrownBy(() -> service.poll(CLIENT_ID, authorization.deviceCode()))
                .isInstanceOf(AuthorizationPendingException.class);
        clock.advance(Duration.ofSeconds(1));
        assertThatThrownBy(() -> service.poll(CLIENT_ID, authorization.deviceCode()))
                .isInstanceOf(SlowDownException.class);

        DeviceCode stored = repository.findByDeviceCodeHash(
                DigestUtils.sha256Hex(authorization.deviceCode())).orElseThrow();
        assertThat(stored.intervalSeconds())
                .isEqualTo(DeviceCodeService.DEFAULT_INTERVAL_SECONDS + DeviceCodeService.INTERVAL_INCREMENT_SECONDS);
    }

    @Test
    void approvedCodeIssuesOnceAndIsConsumed() {
        DeviceViews.Authorization authorization = service.grant(client, Set.of("openid"));
        service.decide("inst-1", "user-1", authorization.userCode(), true);

        DeviceViews.Approved approved = service.poll(CLIENT_ID, authorization.deviceCode());

        assertThat(approved.userId()).isEqualTo("user-1");
        assertThat(approved.scopes()).containsExactly("openid");
        assertThatThrownBy(() -> service.poll(CLIENT_ID, authorization.deviceCode()))
                .isInstanceOf(InvalidGrantException.class);
    }

    @Test
    void describeRejectsUserCodesOfAnotherInstitution() {
        DeviceViews.Authorization authorization = service.grant(client, Set.of("openid"));

        assertThatThrownBy(() -> service.describe("inst-2", authorization.userCode()))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("No device authorization");
    }

    @Test
    void decideRejectsUserCodesOfAnotherInstitutionWithoutApproving() {
        DeviceViews.Authorization authorization = service.grant(client, Set.of("openid"));

        assertThatThrownBy(() -> service.decide(
                "inst-2", "user-9", authorization.userCode(), true))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("No device authorization");

        DeviceCode stored = repository.findByDeviceCodeHash(
                DigestUtils.sha256Hex(authorization.deviceCode())).orElseThrow();
        assertThat(stored.status()).isEqualTo(AuthorizationState.PENDING);
        assertThat(stored.userId()).isNull();
    }

    @Test
    void describeReportsTheApprovalForTheOwningInstitution() {
        DeviceViews.Authorization authorization = service.grant(client, Set.of("openid"));

        DeviceViews.Approval approval = service.describe("inst-1", authorization.userCode());

        assertThat(approval.clientId()).isEqualTo(CLIENT_ID);
        assertThat(approval.status()).isEqualTo(AuthorizationState.PENDING.name());
    }

    @Test
    void deniedCodeIsRejectedWithoutIssuing() {
        DeviceViews.Authorization authorization = service.grant(client, Set.of("openid"));
        service.decide("inst-1", "user-1", authorization.userCode(), false);

        assertThatThrownBy(() -> service.poll(CLIENT_ID, authorization.deviceCode()))
                .isInstanceOf(cn.tolim.brainid.communal.protocol.oauth20.common.exceptions
                        .UserDeniedAuthorizationException.class);
    }

    @Test
    void expiredCodeIsRejected() {
        DeviceViews.Authorization authorization = service.grant(client, Set.of("openid"));
        clock.advance(Duration.ofSeconds(DeviceCodeService.DEVICE_CODE_LIFETIME_SECONDS + 1));

        assertThatThrownBy(() -> service.poll(CLIENT_ID, authorization.deviceCode()))
                .isInstanceOf(ExpiredTokenException.class);

        DeviceCode stored = repository.findByDeviceCodeHash(
                DigestUtils.sha256Hex(authorization.deviceCode())).orElseThrow();
        assertThat(stored.status()).isEqualTo(AuthorizationState.EXPIRED);
    }

    @Test
    void pollForAnotherClientIsRejected() {
        DeviceViews.Authorization authorization = service.grant(client, Set.of("openid"));

        assertThatThrownBy(() -> service.poll("client-2", authorization.deviceCode()))
                .isInstanceOf(InvalidGrantException.class)
                .hasMessageContaining("another client");
    }

    @Test
    void decideOnExpiredCodeReportsExpiry() {
        DeviceViews.Authorization authorization = service.grant(client, Set.of("openid"));
        clock.advance(Duration.ofSeconds(DeviceCodeService.DEVICE_CODE_LIFETIME_SECONDS + 1));

        assertThatThrownBy(() -> service.decide("inst-1", "user-1", authorization.userCode(), true))
                .hasMessageContaining("expired");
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

    private static final class InMemoryDeviceCodeRepository implements DeviceCodeRepository {

        private final Map<String, DeviceCode> entries = new LinkedHashMap<>();

        @Override
        public void insert(DeviceCode deviceCode) {
            entries.put(deviceCode.id(), deviceCode);
        }

        @Override
        public Optional<DeviceCode> findByDeviceCodeHash(String deviceCodeHash) {
            return entries.values().stream()
                    .filter(entry -> entry.deviceCodeHash().equals(deviceCodeHash))
                    .findFirst();
        }

        @Override
        public Optional<DeviceCode> findByUserCodeHash(String userCodeHash) {
            return entries.values().stream()
                    .filter(entry -> entry.userCodeHash().equals(userCodeHash))
                    .findFirst();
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
            DeviceCode entry = entries.get(id);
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
            DeviceCode entry = entries.get(id);
            entries.put(id, new DeviceCode(
                    entry.id(),
                    entry.instId(),
                    entry.clientId(),
                    entry.deviceCodeHash(),
                    entry.userCodeHash(),
                    entry.scope(),
                    entry.userId(),
                    entry.status(),
                    intervalSeconds,
                    entry.expiresAt(),
                    lastPoll,
                    entry.createdDate()));
        }

        private boolean transition(String id, AuthorizationState from, AuthorizationState to, String userId) {
            DeviceCode entry = entries.get(id);
            if (entry == null || entry.status() != from) {
                return false;
            }
            entries.put(id, withStatus(entry, to, userId == null ? entry.userId() : userId));
            return true;
        }

        private static DeviceCode withStatus(DeviceCode entry, AuthorizationState status, String userId) {
            return new DeviceCode(
                    entry.id(),
                    entry.instId(),
                    entry.clientId(),
                    entry.deviceCodeHash(),
                    entry.userCodeHash(),
                    entry.scope(),
                    userId,
                    status,
                    entry.intervalSeconds(),
                    entry.expiresAt(),
                    entry.lastPoll(),
                    entry.createdDate());
        }
    }
}