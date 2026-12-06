package cn.tolim.brainid.sso.passwordless;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.otp.ratelimit.OtpRateLimiter;
import cn.tolim.brainid.communal.authentication.provider.impl.NormalAuthenticationProvider;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.sso.interactive.SignService;
import cn.tolim.brainid.sso.security.LoginCompletionService;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class MagicLinkServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-05T09:00:00Z");
    private static final String BASE_URL = "http://localhost:9000";
    private static final String EMAIL = "alice@example.test";
    private static final int TTL_MINUTES = 15;

    private final FakeMagicLinkStore store = new FakeMagicLinkStore();
    private final CapturingDelivery delivery = new CapturingDelivery();
    private final NormalAuthenticationProvider authenticationProvider =
            mock(NormalAuthenticationProvider.class);
    private final FakeRateLimiter rateLimiter = new FakeRateLimiter();
    private final PasswordlessSessionService sessionService = new PasswordlessSessionService(
            authenticationProvider, user -> { }, mock(AuthTokenService.class),
            mock(SignService.class), mock(LoginCompletionService.class));
    private final MagicLinkService service = new MagicLinkService(
            store, delivery, authenticationProvider, sessionService, rateLimiter,
            Clock.fixed(NOW, ZoneOffset.UTC), TTL_MINUTES);

    @Test
    void storesOnlyTheHashOfTheIssuedTokenAndMailsTheLink() {
        UserInfo user = PasswordlessSessionServiceTest.activeUser();
        when(authenticationProvider.loadUserInfo(EMAIL, "")).thenReturn(user);

        service.request(EMAIL, "203.0.113.7", BASE_URL);

        String link = delivery.onlyLink();
        String prefix = BASE_URL + ApiVersion.PREFIX
                + "/sign/passwordless/magic-link/consume?token=";
        assertThat(link).startsWith(prefix);
        String token = link.substring(prefix.length());
        MagicLink stored = store.only();
        assertThat(stored.tokenHash())
                .hasSize(64)
                .isEqualTo(PasswordlessTokens.sha256Hex(token))
                .isNotEqualTo(token);
        assertThat(stored.userId()).isEqualTo("user-1");
        assertThat(stored.instId()).isEqualTo("inst-1");
        assertThat(stored.email()).isEqualTo(EMAIL);
        assertThat(stored.expiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(TTL_MINUTES)));
        assertThat(stored.used()).isFalse();
        assertThat(stored.createdDate()).isEqualTo(NOW);
    }

    @Test
    void answersGenericSuccessWithoutSendingForAnUnknownAccount() {
        service.request("unknown@example.test", "203.0.113.7", BASE_URL);

        assertThat(store.links).isEmpty();
        assertThat(delivery.links).isEmpty();
    }

    @Test
    void normalizesTheAccountBeforeLookupAndRateLimiting() {
        UserInfo user = PasswordlessSessionServiceTest.activeUser();
        when(authenticationProvider.loadUserInfo(EMAIL, "")).thenReturn(user);

        service.request("  Alice@Example.TEST  ", "203.0.113.7", BASE_URL);

        assertThat(rateLimiter.acquired()).contains("passwordless_magic_link_send:" + EMAIL);
        verify(authenticationProvider).loadUserInfo(EMAIL, "");
    }

    @Test
    void rejectsASecondRequestWithinSixtySeconds() {
        rateLimiter.deny("passwordless_magic_link_send");

        assertThatThrownBy(() -> service.request(EMAIL, "203.0.113.7", BASE_URL))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Please wait");
        verifyNoInteractions(authenticationProvider);
        assertThat(store.links).isEmpty();
    }

    @Test
    void rejectsRequestsOverThePerIpBudget() {
        rateLimiter.deny("passwordless_magic_link_send_ip");

        assertThatThrownBy(() -> service.request(EMAIL, "203.0.113.7", BASE_URL))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Too many");
        verifyNoInteractions(authenticationProvider);
    }

    @Test
    void keepsTheGenericAnswerWhenDeliveryFails() {
        UserInfo user = PasswordlessSessionServiceTest.activeUser();
        when(authenticationProvider.loadUserInfo(EMAIL, "")).thenReturn(user);
        delivery.failure = new IllegalStateException("smtp down");

        service.request(EMAIL, "203.0.113.7", BASE_URL);

        assertThat(store.links).hasSize(1);
    }

    @Test
    void consumesTheLinkOnceAndEstablishesASession() {
        String token = "issued-token";
        store.insert(link(token, false, NOW.plus(Duration.ofMinutes(TTL_MINUTES)), null));
        UserInfo user = PasswordlessSessionServiceTest.activeUser();
        when(authenticationProvider.loadUserInfoById("user-1")).thenReturn(user);

        service.consume(token, "203.0.113.7");

        verify(authenticationProvider).createOnlineTicket(
                any(LoginCredential.class), eq(user));
        MagicLink consumed = store.only();
        assertThat(consumed.used()).isTrue();
        assertThat(consumed.usedDate()).isEqualTo(NOW);
        assertThat(rateLimiter.resets()).contains("passwordless_magic_link_consume:203.0.113.7");
    }

    @Test
    void rejectsAnExpiredLink() {
        String token = "expired-token";
        store.insert(link(token, false, NOW.minusSeconds(1), null));

        assertThatThrownBy(() -> service.consume(token, "203.0.113.7"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("expired");
        assertThat(store.only().used()).isFalse();
        verifyNoInteractions(authenticationProvider);
    }

    @Test
    void rejectsAnAlreadyUsedLink() {
        String token = "used-token";
        store.insert(link(token, true, NOW.plus(Duration.ofMinutes(TTL_MINUTES)), NOW));

        assertThatThrownBy(() -> service.consume(token, "203.0.113.7"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("already been used");
        verifyNoInteractions(authenticationProvider);
    }

    @Test
    void rejectsAnUnknownToken() {
        assertThatThrownBy(() -> service.consume("unknown-token", "203.0.113.7"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("invalid");
        verifyNoInteractions(authenticationProvider);
    }

    @Test
    void rejectsConsumeAttemptsOverTheRateLimit() {
        rateLimiter.deny("passwordless_magic_link_consume");

        assertThatThrownBy(() -> service.consume("token", "203.0.113.7"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Too many");
        verifyNoInteractions(authenticationProvider);
    }

    @Test
    void refusesToSignInALockedAccountEvenWithAValidLink() {
        String token = "locked-token";
        store.insert(link(token, false, NOW.plus(Duration.ofMinutes(TTL_MINUTES)), null));
        UserInfo user = PasswordlessSessionServiceTest.activeUser();
        user.setIsLocked(ConstsStatus.LOCK);
        when(authenticationProvider.loadUserInfoById("user-1")).thenReturn(user);

        assertThatThrownBy(() -> service.consume(token, "203.0.113.7"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("locked");
        verify(authenticationProvider, never())
                .createOnlineTicket(any(LoginCredential.class), eq(user));
    }

    private static MagicLink link(String token, boolean used, Instant expiresAt,
                                  Instant usedDate) {
        return new MagicLink("link-1", "inst-1", "user-1", EMAIL,
                PasswordlessTokens.sha256Hex(token), expiresAt, used, NOW, usedDate);
    }

    private static final class FakeMagicLinkStore implements MagicLinkStore {

        private final Map<String, MagicLink> links = new LinkedHashMap<>();

        @Override
        public void insert(MagicLink link) {
            links.put(link.id(), link);
        }

        @Override
        public Optional<MagicLink> findByTokenHash(String tokenHash) {
            return links.values().stream()
                    .filter(link -> link.tokenHash().equals(tokenHash))
                    .findFirst();
        }

        @Override
        public boolean markUsed(String id, Instant usedAt) {
            MagicLink link = links.get(id);
            if (link == null || link.used() || !usedAt.isBefore(link.expiresAt())) {
                return false;
            }
            links.put(id, new MagicLink(link.id(), link.instId(), link.userId(), link.email(),
                    link.tokenHash(), link.expiresAt(), true, link.createdDate(), usedAt));
            return true;
        }

        MagicLink only() {
            return links.values().stream().findFirst().orElseThrow();
        }
    }

    private static final class CapturingDelivery implements MagicLinkDelivery {

        private final List<String> links = new ArrayList<>();
        private RuntimeException failure;

        @Override
        public void send(UserInfo user, String link, int ttlMinutes) {
            if (failure != null) {
                throw failure;
            }
            links.add(link);
        }

        String onlyLink() {
            return links.get(0);
        }
    }

    private static final class FakeRateLimiter implements OtpRateLimiter {

        private final Set<String> denied = new HashSet<>();
        private final List<String> acquired = new ArrayList<>();
        private final List<String> resets = new ArrayList<>();

        void deny(String scope) {
            denied.add(scope);
        }

        List<String> acquired() {
            return List.copyOf(acquired);
        }

        List<String> resets() {
            return List.copyOf(resets);
        }

        @Override
        public boolean tryAcquire(String scope, String key, int maxAttempts, int windowSeconds) {
            acquired.add(scope + ":" + key);
            return !denied.contains(scope);
        }

        @Override
        public void reset(String scope, String key) {
            resets.add(scope + ":" + key);
        }
    }
}