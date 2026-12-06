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
import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.history.entity.HistoryLogin;
import cn.tolim.brainid.communal.data.history.service.HistoryLoginService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import cn.tolim.brainid.sso.security.LoginCompletionService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class SessionApiService {

    static final int MAX_PAGE_SIZE = 100;
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int INTENT_TTL_SECONDS = 600;
    private static final int OTP_TTL_SECONDS = 300;
    private static final String OTP_SEND_SCOPE = "sessionapi_otp_send";
    private static final int OTP_SEND_LIMIT = 3;
    private static final int OTP_SEND_WINDOW_SECONDS = 300;
    private static final String LOGIN_TYPE = "Session API";
    private static final String LOGIN_CODE = "xe00000004";

    private final SessionApiStore store;
    private final NormalAuthenticationProvider authenticationProvider;
    private final AbstractAuthenticationRealm authenticationRealm;
    private final MailOtpAuthnService mailOtpAuthnService;
    private final SmsOtpAuthnService smsOtpAuthnService;
    private final TimeBasedOtpAuthn timeBasedOtpAuthn;
    private final OtpRateLimiter otpRateLimiter;
    private final SessionManager sessionManager;
    private final HistoryLoginService historyLoginService;
    private final LoginCompletionService loginCompletionService;
    private final AuthTokenService authTokenService;
    private final Clock clock;

    public SessionApiService(SessionApiStore store,
                             NormalAuthenticationProvider authenticationProvider,
                             AbstractAuthenticationRealm authenticationRealm,
                             MailOtpAuthnService mailOtpAuthnService,
                             SmsOtpAuthnService smsOtpAuthnService,
                             TimeBasedOtpAuthn timeBasedOtpAuthn,
                             OtpRateLimiter otpRateLimiter,
                             SessionManager sessionManager,
                             HistoryLoginService historyLoginService,
                             LoginCompletionService loginCompletionService,
                             AuthTokenService authTokenService,
                             Clock clock) {
        this.store = store;
        this.authenticationProvider = authenticationProvider;
        this.authenticationRealm = authenticationRealm;
        this.mailOtpAuthnService = mailOtpAuthnService;
        this.smsOtpAuthnService = smsOtpAuthnService;
        this.timeBasedOtpAuthn = timeBasedOtpAuthn;
        this.otpRateLimiter = otpRateLimiter;
        this.sessionManager = sessionManager;
        this.historyLoginService = historyLoginService;
        this.loginCompletionService = loginCompletionService;
        this.authTokenService = authTokenService;
        this.clock = clock;
    }

    public SessionApiViews.Created create(SessionApiViews.CreateRequest request) {
        Instant now = clock.instant();
        String sessionId = UUID.randomUUID().toString();
        String sessionToken = SessionTokens.generate();
        SessionIntent intent = new SessionIntent(sessionId, SessionTokens.hash(sessionToken),
                now.plusSeconds(INTENT_TTL_SECONDS));
        if (StringUtils.hasText(request.userId())) {
            UserInfo user = authenticationProvider.loadUserInfoById(request.userId());
            if (user == null) {
                throw new NotFoundException("SESSION_USER_NOT_FOUND",
                        "User was not found: " + request.userId());
            }
            intent.bindUser(user.getId(), user.getUsername(), user.getInstId());
        }
        store.save(intent);
        return new SessionApiViews.Created(sessionId, sessionToken, intent.expiresAt());
    }

    public SessionApiViews.Challenge challenge(String sessionId, String sessionToken,
                                               SessionApiViews.ChallengeRequest request) {
        SessionIntent intent = requireIntent(sessionId);
        verifyToken(intent, sessionToken);
        requireUnfinished(intent);
        SessionFactor factor = SessionFactor.fromWire(request.factor());
        UserInfo user = resolveUser(intent, request.username());
        requireActive(user);
        switch (factor) {
            case PASSWORD -> verifyPassword(intent, user, request.password());
            case TOTP -> prepareTotp(intent, user);
            case EMAIL_OTP -> prepareEmailOtp(intent, user);
            case SMS_OTP -> prepareSmsOtp(intent, user);
        }
        store.save(intent);
        SessionIntent.FactorAttempt attempt = intent.factor(factor);
        return new SessionApiViews.Challenge(sessionId, factor.wire(),
                attempt.status().wire(), attempt.expiresAt());
    }

    public SessionApiViews.Established submit(String sessionId, String sessionToken,
                                              SessionApiViews.SubmitRequest request) {
        SessionIntent intent = requireIntent(sessionId);
        verifyToken(intent, sessionToken);
        requireCompletable(intent);
        if (!intent.hasUser()) {
            throw new ValidationException("SESSION_CHALLENGE_REQUIRED",
                    "Challenge a verification factor before submitting the session");
        }
        UserInfo user = resolveUser(intent, null);
        requireActive(user);
        verifyPendingFactors(intent, user, request.code());
        if (intent.verifiedFactors().isEmpty()) {
            throw new ValidationException("SESSION_CHALLENGE_REQUIRED",
                    "Challenge a verification factor before submitting the session");
        }
        // The completion claim keeps the pending-to-established transition single-winner.
        if (!store.tryClaimCompletion(sessionId)) {
            throw new ConflictException("SESSION_ALREADY_COMPLETED",
                    "The session is already being completed: " + sessionId);
        }
        try {
            requireCompletable(requireIntent(sessionId));
            // Multi-factor sessions reach this point once, so the risk decision covers the whole login.
            loginCompletionService.enforceRisk(user);
            LoginCredential credential = new LoginCredential(user.getUsername(), "",
                    AbstractAuthenticationProvider.AuthType.TRUSTED);
            // A verified session factor alone must still clear the second factor configured for the account.
            credential.setRequireMfa(true);
            Authentication authentication = authenticationProvider.createOnlineTicket(credential,
                    user);
            SignPrincipal principal = (SignPrincipal) authentication.getPrincipal();
            boolean pendingTwoFactor = principal.getTwoFactor() > 0;
            // A pending MFA session is parked in the two-factor store until /sign/login/mfa completes it.
            Session session = pendingTwoFactor
                    ? sessionManager.getTwoFactor(principal.getSessionId())
                    : sessionManager.get(principal.getSessionId());
            if (session == null || session.getExpiredTime() == null) {
                throw new IllegalStateException(
                        "The established session could not be read back: " + principal.getSessionId());
            }
            AuthJwt stepUpJwt = pendingTwoFactor
                    ? authTokenService.genAuthJwt(authentication) : null;
            if (!pendingTwoFactor) {
                // The two-factor completion path records the successful sign-in once the code passes.
                authenticationRealm.insertLoginHistory(user, LOGIN_TYPE, "", LOGIN_CODE,
                        WebConstants.LOGIN_RESULT.SUCCESS);
            }
            loginCompletionService.registerAccount(authentication);
            intent.markEstablished(session.getId(),
                    session.getExpiredTime().atZone(ZoneId.systemDefault()).toInstant());
            store.save(intent);
            return new SessionApiViews.Established(session.getId(), user.getId(), user.getUsername(),
                    user.getDisplayName(), intent.establishedExpiresAt(),
                    pendingTwoFactor ? principal.getTwoFactor() : 0,
                    stepUpJwt == null ? null : stepUpJwt.getToken());
        } finally {
            store.releaseCompletionClaim(sessionId);
        }
    }

    public SessionApiViews.SessionView get(String sessionId, String sessionToken,
                                           UserInfo currentUser) {
        SessionIntent intent = requireIntent(sessionId);
        if (!tokenMatches(intent, sessionToken) && !ownedBy(intent, currentUser)) {
            throw new AccessDeniedException("Session access is denied");
        }
        return view(intent);
    }

    public void delete(String sessionId, String sessionToken, UserInfo currentUser) {
        SessionIntent intent = requireIntent(sessionId);
        if (!tokenMatches(intent, sessionToken) && !ownedBy(intent, currentUser)) {
            throw new AccessDeniedException("Session access is denied");
        }
        if (intent.isEstablished()) {
            sessionManager.terminate(intent.establishedSessionId(), intent.userId(),
                    intent.username());
        }
        store.delete(sessionId);
    }

    public SessionApiViews.SessionPage list(UserInfo currentUser, int page, int size) {
        int pageNumber = page < 1 ? 1 : page;
        int pageSize = size < 1 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        HistoryLogin filter = new HistoryLogin();
        filter.setInstId(currentUser.getInstId());
        filter.setPageNumber(pageNumber);
        filter.setPageSize(pageSize);
        JpaPageResults<HistoryLogin> results = historyLoginService.queryOnlineSession(filter);
        List<SessionApiViews.SessionSummary> items = results.getRows().stream()
                .map(row -> new SessionApiViews.SessionSummary(row.getSessionId(), row.getUserId(),
                        row.getUsername(), row.getDisplayName(), row.getLoginTime()))
                .toList();
        return new SessionApiViews.SessionPage(results.getPage(), pageSize, results.getRecords(),
                results.getTotalPage(), items);
    }

    private UserInfo resolveUser(SessionIntent intent, String requestedUsername) {
        if (intent.hasUser()) {
            if (StringUtils.hasText(requestedUsername)
                    && !requestedUsername.equals(intent.username())) {
                throw new ValidationException("SESSION_USER_MISMATCH",
                        "The session already belongs to another user");
            }
            UserInfo user = authenticationProvider.loadUserInfoById(intent.userId());
            if (user == null || !Objects.equals(intent.instId(), user.getInstId())) {
                throw new NotFoundException("SESSION_USER_NOT_FOUND",
                        "User was not found: " + intent.userId());
            }
            return user;
        }
        if (!StringUtils.hasText(requestedUsername)) {
            throw new ValidationException("SESSION_USER_REQUIRED",
                    "A username is required to verify the factor");
        }
        UserInfo user = authenticationProvider.loadUserInfo(requestedUsername, "");
        if (user == null) {
            throw new NotFoundException("SESSION_USER_NOT_FOUND",
                    "User was not found: " + requestedUsername);
        }
        intent.bindUser(user.getId(), user.getUsername(), user.getInstId());
        return user;
    }

    private static void requireActive(UserInfo user) {
        if (user.getIsLocked() == ConstsStatus.LOCK) {
            throw new ValidationException("SESSION_USER_LOCKED", "The account is locked");
        }
        if (user.getStatus() != ConstsStatus.ACTIVE) {
            throw new ValidationException("SESSION_USER_INACTIVE", "The account is not active");
        }
    }

    private void verifyPassword(SessionIntent intent, UserInfo user, String password) {
        if (!StringUtils.hasText(password)) {
            throw new ValidationException("SESSION_PASSWORD_REQUIRED",
                    "The password is required for the password factor");
        }
        try {
            authenticationRealm.passwordMatches(user, password);
        } catch (AuthenticationException exception) {
            intent.recordFailure();
            store.save(intent);
            throw new ValidationException("SESSION_PASSWORD_INVALID",
                    "The password is incorrect");
        }
        intent.resetFailures();
        intent.setFactor(SessionFactor.PASSWORD, SessionIntent.FactorStatus.VERIFIED, null);
    }

    private void prepareTotp(SessionIntent intent, UserInfo user) {
        if (!StringUtils.hasText(user.getSharedSecret())
                || user.getAuthnType() == ConstsTwoFactor.HOTP) {
            throw new ValidationException("SESSION_TOTP_UNAVAILABLE",
                    "Time-based one-time passwords are not enabled for this account");
        }
        intent.setFactor(SessionFactor.TOTP, SessionIntent.FactorStatus.PENDING,
                clock.instant().plusSeconds(OTP_TTL_SECONDS));
    }

    private void prepareEmailOtp(SessionIntent intent, UserInfo user) {
        if (!StringUtils.hasText(user.getEmail())) {
            throw new ValidationException("SESSION_EMAIL_UNAVAILABLE",
                    "The account has no email address");
        }
        requireOtpSendAllowance(intent);
        AbstractOtpAuthn otpAuthn = mailOtpAuthn(user.getInstId());
        if (!otpAuthn.produce(user)) {
            throw new ValidationException("SESSION_OTP_DELIVERY_FAILED",
                    "The verification code could not be delivered");
        }
        intent.setFactor(SessionFactor.EMAIL_OTP, SessionIntent.FactorStatus.PENDING,
                clock.instant().plusSeconds(OTP_TTL_SECONDS));
    }

    private void prepareSmsOtp(SessionIntent intent, UserInfo user) {
        if (!StringUtils.hasText(user.getMobile())) {
            throw new ValidationException("SESSION_SMS_UNAVAILABLE",
                    "The account has no mobile number");
        }
        requireOtpSendAllowance(intent);
        AbstractOtpAuthn otpAuthn = smsOtpAuthn(user.getInstId());
        if (otpAuthn == null) {
            throw new ValidationException("SESSION_SMS_UNAVAILABLE",
                    "No SMS provider is configured for the institution");
        }
        if (!otpAuthn.produce(user)) {
            throw new ValidationException("SESSION_OTP_DELIVERY_FAILED",
                    "The verification code could not be delivered");
        }
        intent.setFactor(SessionFactor.SMS_OTP, SessionIntent.FactorStatus.PENDING,
                clock.instant().plusSeconds(OTP_TTL_SECONDS));
    }

    private void requireOtpSendAllowance(SessionIntent intent) {
        if (!otpRateLimiter.tryAcquire(OTP_SEND_SCOPE, intent.sessionId(), OTP_SEND_LIMIT,
                OTP_SEND_WINDOW_SECONDS)) {
            throw new ValidationException("SESSION_RATE_LIMITED",
                    "Too many verification codes were requested for this session");
        }
    }

    private AbstractOtpAuthn mailOtpAuthn(String instId) {
        try {
            return mailOtpAuthnService.getMailOtpAuthn(instId);
        } catch (RuntimeException exception) {
            // An institution without a usable email sender cannot offer the factor at all.
            throw new ValidationException("SESSION_OTP_DELIVERY_FAILED",
                    "Email verification is not available for the institution", exception);
        }
    }

    private AbstractOtpAuthn smsOtpAuthn(String instId) {
        try {
            return smsOtpAuthnService.getByInstId(instId);
        } catch (RuntimeException exception) {
            // An undeliverable SMS provider configuration must surface as a rejected factor.
            throw new ValidationException("SESSION_OTP_DELIVERY_FAILED",
                    "SMS verification is not available for the institution", exception);
        }
    }

    private void verifyPendingFactors(SessionIntent intent, UserInfo user, String code) {
        List<SessionFactor> pending = intent.pendingFactors();
        if (pending.isEmpty()) {
            return;
        }
        if (!StringUtils.hasText(code)) {
            throw new ValidationException("SESSION_CODE_REQUIRED",
                    "The verification code is required");
        }
        for (SessionFactor factor : pending) {
            if (!clock.instant().isBefore(intent.factor(factor).expiresAt())) {
                throw new ValidationException("SESSION_OTP_EXPIRED",
                        "The verification code has expired");
            }
        }
        for (SessionFactor factor : pending) {
            verifyFactor(intent, user, factor, code);
        }
    }

    private void verifyFactor(SessionIntent intent, UserInfo user, SessionFactor factor,
                              String code) {
        boolean valid = switch (factor) {
            case TOTP -> timeBasedOtpAuthn.validate(user.getSharedSecret(), code);
            case EMAIL_OTP -> mailOtpAuthn(user.getInstId()).validate(otpProbe(user), code);
            case SMS_OTP -> validateSmsOtp(user, code);
            case PASSWORD -> throw new IllegalStateException(
                    "The password factor is verified when it is challenged");
        };
        if (!valid) {
            intent.recordFailure();
            store.save(intent);
            throw new ValidationException("SESSION_CODE_INVALID",
                    "The verification code is invalid");
        }
        intent.setFactor(factor, SessionIntent.FactorStatus.VERIFIED,
                intent.factor(factor).expiresAt());
        intent.resetFailures();
    }

    private boolean validateSmsOtp(UserInfo user, String code) {
        AbstractOtpAuthn otpAuthn = smsOtpAuthn(user.getInstId());
        if (otpAuthn == null) {
            throw new ValidationException("SESSION_SMS_UNAVAILABLE",
                    "No SMS provider is configured for the institution");
        }
        return otpAuthn.validate(otpProbe(user), code);
    }

    private static UserInfo otpProbe(UserInfo user) {
        UserInfo probe = new UserInfo();
        probe.setId(user.getId());
        probe.setUsername(user.getUsername());
        return probe;
    }

    private static void requireUnfinished(SessionIntent intent) {
        if (intent.isEstablished()) {
            throw new ConflictException("SESSION_ALREADY_ESTABLISHED",
                    "The session is already established: " + intent.sessionId());
        }
        if (intent.isLocked()) {
            throw new ConflictException("SESSION_LOCKED",
                    "The session intent is locked after too many failed attempts");
        }
    }

    private static void requireCompletable(SessionIntent intent) {
        if (intent.isEstablished()) {
            throw new ConflictException("SESSION_ALREADY_COMPLETED",
                    "The session was already completed: " + intent.sessionId());
        }
        if (intent.isLocked()) {
            throw new ConflictException("SESSION_LOCKED",
                    "The session intent is locked after too many failed attempts");
        }
    }

    private SessionIntent requireIntent(String sessionId) {
        return store.find(sessionId)
                .orElseThrow(() -> new NotFoundException("SESSION_NOT_FOUND",
                        "Session was not found or has expired: " + sessionId));
    }

    private static void verifyToken(SessionIntent intent, String sessionToken) {
        if (!tokenMatches(intent, sessionToken)) {
            throw new ValidationException("SESSION_TOKEN_INVALID",
                    "The session token is invalid");
        }
    }

    private static boolean tokenMatches(SessionIntent intent, String sessionToken) {
        return StringUtils.hasText(sessionToken)
                && CryptoFacade.constantTimeEquals(intent.tokenHash(),
                SessionTokens.hash(sessionToken));
    }

    private static boolean ownedBy(SessionIntent intent, UserInfo currentUser) {
        return currentUser != null && intent.hasUser()
                && intent.userId().equals(currentUser.getId());
    }

    private static SessionApiViews.SessionView view(SessionIntent intent) {
        List<SessionApiViews.Factor> factors = intent.factors().entrySet().stream()
                .map(entry -> new SessionApiViews.Factor(entry.getKey().wire(),
                        entry.getValue().status().wire()))
                .toList();
        Instant expiresAt = intent.isEstablished()
                ? intent.establishedExpiresAt() : intent.expiresAt();
        return new SessionApiViews.SessionView(intent.sessionId(), intent.status().wire(),
                intent.userId(), intent.username(), expiresAt, factors);
    }
}