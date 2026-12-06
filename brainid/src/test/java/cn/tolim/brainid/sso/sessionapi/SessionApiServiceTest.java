package cn.tolim.brainid.sso.sessionapi;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.realm.AbstractAuthenticationRealm;
import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.MailOtpAuthnService;
import cn.tolim.brainid.communal.authentication.otp.impl.TimeBasedOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.ratelimit.OtpRateLimiter;
import cn.tolim.brainid.communal.authentication.otp.sms.SmsOtpAuthnService;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.impl.NormalAuthenticationProvider;
import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.constant.auth.ConstsTwoFactor;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.history.entity.HistoryLogin;
import cn.tolim.brainid.communal.data.history.service.HistoryLoginService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import cn.tolim.brainid.sso.security.LoginCompletionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SessionApiServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-02T03:04:05Z");
    private static final String USER_ID = "user-1";
    private static final String SESSION_ID = "session-1";

    private final MutableClock clock = new MutableClock(NOW);
    private final SessionApiStore store = new InMemorySessionApiStore(clock);
    private final NormalAuthenticationProvider authenticationProvider =
            mock(NormalAuthenticationProvider.class);
    private final AbstractAuthenticationRealm authenticationRealm =
            mock(AbstractAuthenticationRealm.class);
    private final MailOtpAuthnService mailOtpAuthnService = mock(MailOtpAuthnService.class);
    private final SmsOtpAuthnService smsOtpAuthnService = mock(SmsOtpAuthnService.class);
    private final TimeBasedOtpAuthn timeBasedOtpAuthn = mock(TimeBasedOtpAuthn.class);
    private final OtpRateLimiter otpRateLimiter = mock(OtpRateLimiter.class);
    private final SessionManager sessionManager = mock(SessionManager.class);
    private final HistoryLoginService historyLoginService = mock(HistoryLoginService.class);
    private final LoginCompletionService loginCompletionService =
            mock(LoginCompletionService.class);
    private final AuthTokenService authTokenService = mock(AuthTokenService.class);

    private SessionApiService service;
    private UserInfo user;
    private UsernamePasswordAuthenticationToken onlineTicket;

    @BeforeEach
    void setUp() {
        service = new SessionApiService(store, authenticationProvider, authenticationRealm,
                mailOtpAuthnService, smsOtpAuthnService, timeBasedOtpAuthn, otpRateLimiter,
                sessionManager, historyLoginService, loginCompletionService, authTokenService,
                clock);
        user = activeUser();
        when(authenticationProvider.loadUserInfoById(USER_ID)).thenReturn(user);
        when(otpRateLimiter.tryAcquire(anyString(), anyString(), anyInt(), anyInt()))
                .thenReturn(true);
    }

    @Test
    void createsASessionIntentWithAnOpaqueToken() {
        SessionApiViews.Created created = service.create(new SessionApiViews.CreateRequest(null));

        assertThat(created.sessionToken()).matches("[A-Za-z0-9_-]{43}");
        assertThat(created.expiresAt()).isEqualTo(NOW.plusSeconds(600));
        SessionIntent intent = store.find(created.sessionId()).orElseThrow();
        assertThat(intent.tokenHash()).isEqualTo(SessionTokens.hash(created.sessionToken()));
        assertThat(intent.tokenHash()).isNotEqualTo(created.sessionToken());
        assertThat(intent.hasUser()).isFalse();
        assertThat(intent.status()).isEqualTo(SessionIntent.Status.PENDING);
    }

    @Test
    void createBindsTheUserHintToTheIntent() {
        SessionApiViews.Created created = service.create(
                new SessionApiViews.CreateRequest(USER_ID));

        SessionIntent intent = store.find(created.sessionId()).orElseThrow();
        assertThat(intent.userId()).isEqualTo(USER_ID);
        assertThat(intent.username()).isEqualTo("alice");
        assertThat(intent.instId()).isEqualTo("inst-1");
    }

    @Test
    void createRejectsAnUnknownUserHint() {
        assertThatThrownBy(() -> service.create(new SessionApiViews.CreateRequest("missing")))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("missing");
    }

    @Test
    void bindsAnUnboundIntentToTheChallengedUser() {
        SessionApiViews.Created created = service.create(new SessionApiViews.CreateRequest(null));
        when(authenticationProvider.loadUserInfo("alice", "")).thenReturn(user);

        service.challenge(created.sessionId(), created.sessionToken(),
                new SessionApiViews.ChallengeRequest("totp", "alice", null));

        SessionIntent intent = store.find(created.sessionId()).orElseThrow();
        assertThat(intent.userId()).isEqualTo(USER_ID);
        assertThat(intent.instId()).isEqualTo("inst-1");
    }

    @Test
    void rejectsAChallengeForAnotherUser() {
        SessionApiViews.Created created = service.create(
                new SessionApiViews.CreateRequest(USER_ID));

        assertThatThrownBy(() -> service.challenge(created.sessionId(), created.sessionToken(),
                new SessionApiViews.ChallengeRequest("totp", "bob", null)))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("another user");
        verify(mailOtpAuthnService, times(0)).getMailOtpAuthn(anyString());
    }

    @Test
    void rejectsAUserThatNoLongerBelongsToTheIntentTenant() {
        SessionApiViews.Created created = service.create(
                new SessionApiViews.CreateRequest(USER_ID));
        user.setInstId("inst-2");

        assertThatThrownBy(() -> service.challenge(created.sessionId(), created.sessionToken(),
                new SessionApiViews.ChallengeRequest("totp", null, null)))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining(USER_ID);
    }

    @Test
    void rejectsEmailOtpWhenTheAccountHasNoEmail() {
        user.setEmail(null);
        SessionApiViews.Created created = service.create(
                new SessionApiViews.CreateRequest(USER_ID));

        ValidationException exception = catchThrowableOfType(() -> service.challenge(
                created.sessionId(), created.sessionToken(),
                new SessionApiViews.ChallengeRequest("email_otp", null, null)),
                ValidationException.class);

        assertThat(exception.getCode()).isEqualTo("SESSION_EMAIL_UNAVAILABLE");
    }

    @Test
    void rejectsSmsOtpWhenNoProviderIsConfigured() {
        when(smsOtpAuthnService.getByInstId("inst-1")).thenReturn(null);
        SessionApiViews.Created created = service.create(
                new SessionApiViews.CreateRequest(USER_ID));

        ValidationException exception = catchThrowableOfType(() -> service.challenge(
                created.sessionId(), created.sessionToken(),
                new SessionApiViews.ChallengeRequest("sms_otp", null, null)),
                ValidationException.class);

        assertThat(exception.getCode()).isEqualTo("SESSION_SMS_UNAVAILABLE");
    }

    @Test
    void rejectsOtpChallengesBeyondTheSendLimit() {
        when(otpRateLimiter.tryAcquire(anyString(), anyString(), anyInt(), anyInt()))
                .thenReturn(false);
        SessionApiViews.Created created = service.create(
                new SessionApiViews.CreateRequest(USER_ID));

        ValidationException exception = catchThrowableOfType(() -> service.challenge(
                created.sessionId(), created.sessionToken(),
                new SessionApiViews.ChallengeRequest("email_otp", null, null)),
                ValidationException.class);

        assertThat(exception.getCode()).isEqualTo("SESSION_RATE_LIMITED");
        verify(mailOtpAuthnService, times(0)).getMailOtpAuthn(anyString());
    }

    @Test
    void establishesTheSessionAfterThePasswordChallenge() {
        when(authenticationRealm.passwordMatches(user, "secret")).thenReturn(true);
        stubOnlineTicket();
        SessionApiViews.Created created = service.create(
                new SessionApiViews.CreateRequest(USER_ID));

        SessionApiViews.Challenge challenge = service.challenge(created.sessionId(),
                created.sessionToken(),
                new SessionApiViews.ChallengeRequest("password", null, "secret"));
        assertThat(challenge.status()).isEqualTo("verified");
        assertThat(challenge.expiresAt()).isNull();

        SessionApiViews.Established established = service.submit(created.sessionId(),
                created.sessionToken(), new SessionApiViews.SubmitRequest(null));

        assertThat(established.sessionId()).isEqualTo(SESSION_ID);
        assertThat(established.userId()).isEqualTo(USER_ID);
        assertThat(established.username()).isEqualTo("alice");
        assertThat(established.displayName()).isEqualTo("Alice");
        assertThat(established.expiresAt()).isEqualTo(NOW.plusSeconds(1800));
        assertThat(established.twoFactor()).isZero();
        assertThat(established.stepUpToken()).isNull();
        ArgumentCaptor<LoginCredential> credential = ArgumentCaptor.forClass(LoginCredential.class);
        verify(authenticationProvider).createOnlineTicket(credential.capture(), eq(user));
        assertThat(credential.getValue().getAuthType())
                .isEqualTo(AbstractAuthenticationProvider.AuthType.TRUSTED);
        assertThat(credential.getValue().isRequireMfa()).isTrue();
        verify(authenticationRealm).insertLoginHistory(eq(user), eq("Session API"), eq(""),
                eq("xe00000004"), eq(WebConstants.LOGIN_RESULT.SUCCESS));
        InOrder order = inOrder(loginCompletionService, authenticationProvider);
        order.verify(loginCompletionService).enforceRisk(user);
        order.verify(authenticationProvider).createOnlineTicket(any(LoginCredential.class),
                eq(user));
        order.verify(loginCompletionService).registerAccount(onlineTicket);
        assertThat(store.find(created.sessionId()).orElseThrow().status())
                .isEqualTo(SessionIntent.Status.ESTABLISHED);
    }

    @Test
    void returnsAStepUpTokenWhenTheSessionAwaitsTheSecondFactor() {
        when(authenticationRealm.passwordMatches(user, "secret")).thenReturn(true);
        stubTwoFactorOnlineTicket();
        AuthJwt stepUp = new AuthJwt("ticket", "Bearer", "step-up-token", "refresh", 60, null,
                USER_ID, "alice", "alice", "Alice", "alice@example.test",
                "inst-1", "BrainID", 0, List.of());
        when(authTokenService.genAuthJwt(onlineTicket)).thenReturn(stepUp);
        SessionApiViews.Created created = service.create(
                new SessionApiViews.CreateRequest(USER_ID));
        service.challenge(created.sessionId(), created.sessionToken(),
                new SessionApiViews.ChallengeRequest("password", null, "secret"));

        SessionApiViews.Established established = service.submit(created.sessionId(),
                created.sessionToken(), new SessionApiViews.SubmitRequest(null));

        assertThat(established.sessionId()).isEqualTo(SESSION_ID);
        assertThat(established.twoFactor()).isEqualTo(ConstsTwoFactor.TOTP);
        assertThat(established.stepUpToken()).isEqualTo("step-up-token");
        verify(authenticationRealm, never()).insertLoginHistory(any(), anyString(), anyString(),
                anyString(), anyString());
        verify(loginCompletionService).registerAccount(onlineTicket);
        assertThat(store.find(created.sessionId()).orElseThrow().status())
                .isEqualTo(SessionIntent.Status.ESTABLISHED);
    }

    @Test
    void evaluatesRiskOnceForAMultiFactorLogin() {
        when(authenticationRealm.passwordMatches(user, "secret")).thenReturn(true);
        when(timeBasedOtpAuthn.validate("encoded-secret", "654321")).thenReturn(true);
        stubOnlineTicket();
        SessionApiViews.Created created = service.create(
                new SessionApiViews.CreateRequest(USER_ID));
        service.challenge(created.sessionId(), created.sessionToken(),
                new SessionApiViews.ChallengeRequest("password", null, "secret"));
        service.challenge(created.sessionId(), created.sessionToken(),
                new SessionApiViews.ChallengeRequest("totp", null, null));
        verify(loginCompletionService, never()).enforceRisk(any());

        service.submit(created.sessionId(), created.sessionToken(),
                new SessionApiViews.SubmitRequest("654321"));

        verify(loginCompletionService, times(1)).enforceRisk(user);
        verify(loginCompletionService, times(1)).registerAccount(onlineTicket);
    }

    @Test
    void rejectsASignInBlockedByRiskWithoutEstablishingTheSession() {
        when(authenticationRealm.passwordMatches(user, "secret")).thenReturn(true);
        doThrow(new ValidationException("RISK_BLOCKED", "This sign-in was blocked"))
                .when(loginCompletionService).enforceRisk(user);
        SessionApiViews.Created created = service.create(
                new SessionApiViews.CreateRequest(USER_ID));
        service.challenge(created.sessionId(), created.sessionToken(),
                new SessionApiViews.ChallengeRequest("password", null, "secret"));

        assertThatThrownBy(() -> service.submit(created.sessionId(), created.sessionToken(),
                new SessionApiViews.SubmitRequest(null)))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("blocked");
        verify(authenticationProvider, never()).createOnlineTicket(any(), any());
        verify(loginCompletionService, never()).registerAccount(any());
        verify(authenticationRealm, never()).insertLoginHistory(any(), anyString(), anyString(),
                anyString(), anyString());
        assertThat(store.find(created.sessionId()).orElseThrow().status())
                .isEqualTo(SessionIntent.Status.PENDING);
    }

    @Test
    void locksTheSessionIntentAfterFiveWrongPasswords() {
        when(authenticationRealm.passwordMatches(user, "wrong"))
                .thenThrow(new BadCredentialsException("bad credentials"));
        SessionApiViews.Created created = service.create(
                new SessionApiViews.CreateRequest(USER_ID));
        SessionApiViews.ChallengeRequest request =
                new SessionApiViews.ChallengeRequest("password", null, "wrong");

        for (int attempt = 0; attempt < SessionIntent.MAX_FAILURES; attempt++) {
            assertThatThrownBy(() -> service.challenge(created.sessionId(),
                    created.sessionToken(), request))
                    .isInstanceOf(ValidationException.class)
                    .hasMessage("The password is incorrect");
        }

        assertThat(store.find(created.sessionId()).orElseThrow().failures())
                .isEqualTo(SessionIntent.MAX_FAILURES);
        assertThatThrownBy(() -> service.challenge(created.sessionId(), created.sessionToken(),
                request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("locked");
        verify(authenticationRealm, times(SessionIntent.MAX_FAILURES))
                .passwordMatches(user, "wrong");
    }

    @Test
    void rejectsChallengesForAnEstablishedSession() {
        when(authenticationRealm.passwordMatches(user, "secret")).thenReturn(true);
        stubOnlineTicket();
        SessionApiViews.Created created = service.create(
                new SessionApiViews.CreateRequest(USER_ID));
        service.challenge(created.sessionId(), created.sessionToken(),
                new SessionApiViews.ChallengeRequest("password", null, "secret"));
        service.submit(created.sessionId(), created.sessionToken(),
                new SessionApiViews.SubmitRequest(null));

        assertThatThrownBy(() -> service.challenge(created.sessionId(), created.sessionToken(),
                new SessionApiViews.ChallengeRequest("password", null, "secret")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already established");
    }

    @Test
    void rejectsASecondSubmitOfACompletedSession() {
        when(authenticationRealm.passwordMatches(user, "secret")).thenReturn(true);
        stubOnlineTicket();
        SessionApiViews.Created created = service.create(
                new SessionApiViews.CreateRequest(USER_ID));
        service.challenge(created.sessionId(), created.sessionToken(),
                new SessionApiViews.ChallengeRequest("password", null, "secret"));
        service.submit(created.sessionId(), created.sessionToken(),
                new SessionApiViews.SubmitRequest(null));

        ConflictException exception = catchThrowableOfType(() -> service.submit(
                created.sessionId(), created.sessionToken(),
                new SessionApiViews.SubmitRequest(null)), ConflictException.class);

        assertThat(exception.getCode()).isEqualTo("SESSION_ALREADY_COMPLETED");
        verify(authenticationProvider, times(1))
                .createOnlineTicket(any(LoginCredential.class), eq(user));
    }

    @Test
    void concurrentSubmitsEstablishExactlyOneSession() throws Exception {
        when(authenticationRealm.passwordMatches(user, "secret")).thenReturn(true);
        stubOnlineTicket();
        SessionApiViews.Created created = service.create(
                new SessionApiViews.CreateRequest(USER_ID));
        service.challenge(created.sessionId(), created.sessionToken(),
                new SessionApiViews.ChallengeRequest("password", null, "secret"));
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Object>> futures = new ArrayList<>();
            for (int task = 0; task < 2; task++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    try {
                        return service.submit(created.sessionId(), created.sessionToken(),
                                new SessionApiViews.SubmitRequest(null));
                    } catch (ConflictException exception) {
                        return exception;
                    }
                }));
            }
            start.countDown();
            List<Object> outcomes = new ArrayList<>();
            for (Future<Object> future : futures) {
                outcomes.add(future.get(10, TimeUnit.SECONDS));
            }

            assertThat(outcomes)
                    .filteredOn(SessionApiViews.Established.class::isInstance).hasSize(1);
            assertThat(outcomes)
                    .filteredOn(ConflictException.class::isInstance).singleElement()
                    .satisfies(outcome -> assertThat(((ConflictException) outcome).getCode())
                            .isEqualTo("SESSION_ALREADY_COMPLETED"));
            verify(authenticationProvider, times(1))
                    .createOnlineTicket(any(LoginCredential.class), eq(user));
            assertThat(store.find(created.sessionId()).orElseThrow().status())
                    .isEqualTo(SessionIntent.Status.ESTABLISHED);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void requiresTheChallengeBeforeSubmitting() {
        SessionApiViews.Created created = service.create(new SessionApiViews.CreateRequest(null));

        ValidationException exception = catchThrowableOfType(() -> service.submit(
                created.sessionId(), created.sessionToken(),
                new SessionApiViews.SubmitRequest(null)), ValidationException.class);

        assertThat(exception.getCode()).isEqualTo("SESSION_CHALLENGE_REQUIRED");
        verify(loginCompletionService, never()).enforceRisk(any());
    }

    @Test
    void establishesTheSessionAfterTheTotpIsVerified() {
        when(timeBasedOtpAuthn.validate("encoded-secret", "654321")).thenReturn(true);
        stubOnlineTicket();
        SessionApiViews.Created created = service.create(
                new SessionApiViews.CreateRequest(USER_ID));

        SessionApiViews.Challenge challenge = service.challenge(created.sessionId(),
                created.sessionToken(),
                new SessionApiViews.ChallengeRequest("totp", null, null));
        assertThat(challenge.status()).isEqualTo("pending");
        assertThat(challenge.expiresAt()).isEqualTo(NOW.plusSeconds(300));

        SessionApiViews.Established established = service.submit(created.sessionId(),
                created.sessionToken(), new SessionApiViews.SubmitRequest("654321"));

        assertThat(established.sessionId()).isEqualTo(SESSION_ID);
    }

    @Test
    void rejectsTotpWhenNoSharedSecretIsConfigured() {
        user.setSharedSecret(null);

        ValidationException exception = challengeTotp();

        assertThat(exception.getCode()).isEqualTo("SESSION_TOTP_UNAVAILABLE");
    }

    @Test
    void rejectsTotpWhenHotpIsTheActiveSecondFactor() {
        user.setAuthnType(ConstsTwoFactor.HOTP);

        ValidationException exception = challengeTotp();

        assertThat(exception.getCode()).isEqualTo("SESSION_TOTP_UNAVAILABLE");
    }

    @Test
    void establishesTheSessionAfterTheEmailOtpIsVerified() {
        AbstractOtpAuthn mailAuthn = mock(AbstractOtpAuthn.class);
        when(mailOtpAuthnService.getMailOtpAuthn("inst-1")).thenReturn(mailAuthn);
        when(mailAuthn.produce(user)).thenReturn(true);
        when(mailAuthn.validate(any(UserInfo.class), eq("123456"))).thenReturn(true);
        stubOnlineTicket();
        SessionApiViews.Created created = service.create(
                new SessionApiViews.CreateRequest(USER_ID));

        SessionApiViews.Challenge challenge = service.challenge(created.sessionId(),
                created.sessionToken(),
                new SessionApiViews.ChallengeRequest("email_otp", null, null));
        assertThat(challenge.status()).isEqualTo("pending");

        SessionApiViews.Established established = service.submit(created.sessionId(),
                created.sessionToken(), new SessionApiViews.SubmitRequest("123456"));

        assertThat(established.sessionId()).isEqualTo(SESSION_ID);
        ArgumentCaptor<UserInfo> probe = ArgumentCaptor.forClass(UserInfo.class);
        verify(mailAuthn).validate(probe.capture(), eq("123456"));
        assertThat(probe.getValue().getUsername()).isEqualTo("alice");
        assertThat(probe.getValue().getPassword()).isNull();
    }

    @Test
    void rejectsAnExpiredOtpChallenge() {
        AbstractOtpAuthn mailAuthn = mock(AbstractOtpAuthn.class);
        when(mailOtpAuthnService.getMailOtpAuthn("inst-1")).thenReturn(mailAuthn);
        when(mailAuthn.produce(user)).thenReturn(true);
        SessionApiViews.Created created = service.create(
                new SessionApiViews.CreateRequest(USER_ID));
        service.challenge(created.sessionId(), created.sessionToken(),
                new SessionApiViews.ChallengeRequest("email_otp", null, null));
        clock.advance(Duration.ofSeconds(301));

        ValidationException exception = catchThrowableOfType(() -> service.submit(
                created.sessionId(), created.sessionToken(),
                new SessionApiViews.SubmitRequest("123456")), ValidationException.class);

        assertThat(exception.getCode()).isEqualTo("SESSION_OTP_EXPIRED");
        verify(mailAuthn, times(0)).validate(any(UserInfo.class), anyString());
    }

    @Test
    void countsAnInvalidOtpCodeAsAFailure() {
        AbstractOtpAuthn mailAuthn = mock(AbstractOtpAuthn.class);
        when(mailOtpAuthnService.getMailOtpAuthn("inst-1")).thenReturn(mailAuthn);
        when(mailAuthn.produce(user)).thenReturn(true);
        when(mailAuthn.validate(any(UserInfo.class), eq("000000"))).thenReturn(false);
        SessionApiViews.Created created = service.create(
                new SessionApiViews.CreateRequest(USER_ID));
        service.challenge(created.sessionId(), created.sessionToken(),
                new SessionApiViews.ChallengeRequest("email_otp", null, null));

        ValidationException exception = catchThrowableOfType(() -> service.submit(
                created.sessionId(), created.sessionToken(),
                new SessionApiViews.SubmitRequest("000000")), ValidationException.class);

        assertThat(exception.getCode()).isEqualTo("SESSION_CODE_INVALID");
        SessionIntent intent = store.find(created.sessionId()).orElseThrow();
        assertThat(intent.failures()).isEqualTo(1);
        assertThat(intent.status()).isEqualTo(SessionIntent.Status.PENDING);
    }

    @Test
    void rejectsAnInvalidSessionToken() {
        SessionApiViews.Created created = service.create(
                new SessionApiViews.CreateRequest(USER_ID));
        SessionApiViews.ChallengeRequest request =
                new SessionApiViews.ChallengeRequest("totp", null, null);

        assertThatThrownBy(() -> service.challenge(created.sessionId(), "invalid", request))
                .isInstanceOf(ValidationException.class)
                .hasMessage("The session token is invalid");
        assertThatThrownBy(() -> service.challenge(created.sessionId(), null, request))
                .isInstanceOf(ValidationException.class)
                .hasMessage("The session token is invalid");
    }

    @Test
    void getRequiresTheSessionTokenOrTheOwner() {
        SessionApiViews.Created created = service.create(
                new SessionApiViews.CreateRequest(USER_ID));
        UserInfo owner = new UserInfo();
        owner.setId(USER_ID);
        UserInfo stranger = new UserInfo();
        stranger.setId("user-2");

        assertThat(service.get(created.sessionId(), created.sessionToken(), null).status())
                .isEqualTo("pending");
        assertThat(service.get(created.sessionId(), null, owner).sessionId())
                .isEqualTo(created.sessionId());
        assertThatThrownBy(() -> service.get(created.sessionId(), "invalid", stranger))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.get(created.sessionId(), null, null))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void deleteTerminatesTheEstablishedSession() {
        when(authenticationRealm.passwordMatches(user, "secret")).thenReturn(true);
        stubOnlineTicket();
        SessionApiViews.Created created = service.create(
                new SessionApiViews.CreateRequest(USER_ID));
        service.challenge(created.sessionId(), created.sessionToken(),
                new SessionApiViews.ChallengeRequest("password", null, "secret"));
        service.submit(created.sessionId(), created.sessionToken(),
                new SessionApiViews.SubmitRequest(null));

        service.delete(created.sessionId(), created.sessionToken(), null);

        verify(sessionManager).terminate(SESSION_ID, USER_ID, "alice");
        assertThat(store.find(created.sessionId())).isEmpty();
        assertThatThrownBy(() -> service.get(created.sessionId(), created.sessionToken(), null))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void deleteRejectsUsersThatDoNotOwnTheSession() {
        SessionApiViews.Created created = service.create(
                new SessionApiViews.CreateRequest(USER_ID));
        UserInfo stranger = new UserInfo();
        stranger.setId("user-2");

        assertThatThrownBy(() -> service.delete(created.sessionId(), null, stranger))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(store.find(created.sessionId())).isPresent();
    }

    @Test
    void rejectsAnExpiredSessionIntent() {
        SessionApiViews.Created created = service.create(
                new SessionApiViews.CreateRequest(USER_ID));
        clock.advance(Duration.ofSeconds(601));

        assertThatThrownBy(() -> service.get(created.sessionId(), created.sessionToken(), null))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("expired");
        assertThat(store.find(created.sessionId())).isEmpty();
    }

    @Test
    void listsTheAdministratorInstitutionSessionsPage() {
        HistoryLogin row = new HistoryLogin();
        row.setSessionId("session-9");
        row.setUserId("user-9");
        row.setUsername("bob");
        row.setDisplayName("Bob");
        row.setLoginTime(new Date(1700000000000L));
        when(historyLoginService.queryOnlineSession(any(HistoryLogin.class)))
                .thenReturn(new JpaPageResults<>(2, 10, 11L, List.of(row)));
        UserInfo administrator = new UserInfo();
        administrator.setId("admin-1");
        administrator.setInstId("inst-1");

        SessionApiViews.SessionPage page = service.list(administrator, 2, 10);

        assertThat(page.page()).isEqualTo(2);
        assertThat(page.size()).isEqualTo(10);
        assertThat(page.total()).isEqualTo(11);
        assertThat(page.totalPages()).isEqualTo(2);
        assertThat(page.items()).containsExactly(new SessionApiViews.SessionSummary(
                "session-9", "user-9", "bob", "Bob", row.getLoginTime()));
        ArgumentCaptor<HistoryLogin> filter = ArgumentCaptor.forClass(HistoryLogin.class);
        verify(historyLoginService).queryOnlineSession(filter.capture());
        assertThat(filter.getValue().getInstId()).isEqualTo("inst-1");
        assertThat(filter.getValue().getPageNumber()).isEqualTo(2);
        assertThat(filter.getValue().getPageSize()).isEqualTo(10);
    }

    @Test
    void capsTheRequestedPageSize() {
        when(historyLoginService.queryOnlineSession(any(HistoryLogin.class)))
                .thenReturn(new JpaPageResults<>(1, SessionApiService.MAX_PAGE_SIZE, 0L, List.of()));
        UserInfo administrator = new UserInfo();
        administrator.setId("admin-1");
        administrator.setInstId("inst-1");

        SessionApiViews.SessionPage page = service.list(administrator, 0, 5000);

        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(SessionApiService.MAX_PAGE_SIZE);
    }

    private ValidationException challengeTotp() {
        SessionApiViews.Created created = service.create(
                new SessionApiViews.CreateRequest(USER_ID));
        return catchThrowableOfType(() -> service.challenge(created.sessionId(),
                created.sessionToken(),
                new SessionApiViews.ChallengeRequest("totp", null, null)),
                ValidationException.class);
    }

    private void stubOnlineTicket() {
        Session session = new Session(SESSION_ID);
        session.setExpiredTime(LocalDateTime.ofInstant(NOW.plusSeconds(1800),
                ZoneId.systemDefault()));
        SignPrincipal principal = new SignPrincipal(user, session);
        onlineTicket = new UsernamePasswordAuthenticationToken(principal, "PASSWORD", List.of());
        when(authenticationProvider.createOnlineTicket(any(LoginCredential.class), eq(user)))
                .thenReturn(onlineTicket);
        when(sessionManager.get(SESSION_ID)).thenReturn(session);
    }

    private void stubTwoFactorOnlineTicket() {
        Session session = new Session(SESSION_ID);
        session.setExpiredTime(LocalDateTime.ofInstant(NOW.plusSeconds(1800),
                ZoneId.systemDefault()));
        SignPrincipal principal = new SignPrincipal(user, session);
        principal.setTwoFactor(ConstsTwoFactor.TOTP);
        onlineTicket = new UsernamePasswordAuthenticationToken(principal, "PASSWORD", List.of());
        when(authenticationProvider.createOnlineTicket(any(LoginCredential.class), eq(user)))
                .thenReturn(onlineTicket);
        when(sessionManager.getTwoFactor(SESSION_ID)).thenReturn(session);
    }

    private static UserInfo activeUser() {
        UserInfo active = new UserInfo();
        active.setId(USER_ID);
        active.setUsername("alice");
        active.setDisplayName("Alice");
        active.setInstId("inst-1");
        active.setOrgId("org-1");
        active.setStatus(ConstsStatus.ACTIVE);
        active.setIsLocked(ConstsStatus.UNLOCK);
        active.setEmail("alice@example.test");
        active.setMobile("13800000000");
        active.setSharedSecret("encoded-secret");
        active.setAuthnType(ConstsTwoFactor.TOTP);
        return active;
    }

    private static final class MutableClock extends Clock {

        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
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

        private void advance(Duration duration) {
            instant = instant.plus(duration);
        }
    }
}