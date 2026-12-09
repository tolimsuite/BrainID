package cn.tolim.brainid.authentication.web.session;

import java.util.Objects;

import cn.tolim.brainid.authentication.core.domain.AuthenticationResult;
import cn.tolim.brainid.authentication.core.domain.CodeChannel;
import cn.tolim.brainid.authentication.core.service.AuthenticationService;
import cn.tolim.brainid.authentication.core.service.VerificationCodeFlow;
import cn.tolim.brainid.communal.core.error.TooManyRequestsException;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.communal.ratelimit.limit.RateLimitPolicy;
import cn.tolim.brainid.communal.ratelimit.limit.RateLimiter;
import cn.tolim.brainid.core.identity.account.LocalAccountDirectory;
import cn.tolim.brainid.core.identity.account.LocalAccountRef;
import cn.tolim.brainid.core.identity.domain.LoginName;
import cn.tolim.brainid.core.session.error.SessionErrorCodes;
import cn.tolim.brainid.core.session.login.LoginSessions;
import cn.tolim.brainid.core.session.token.SessionInfo;

public final class SessionService {

    private final AuthenticationService authentication;
    private final VerificationCodeFlow verificationCodes;
    private final LoginSessions sessions;
    private final LocalAccountDirectory accounts;
    private final RateLimiter rateLimiter;
    private final RateLimitPolicy loginRateLimit;

    public SessionService(
            AuthenticationService authentication,
            VerificationCodeFlow verificationCodes,
            LoginSessions sessions,
            LocalAccountDirectory accounts,
            RateLimiter rateLimiter,
            RateLimitPolicy loginRateLimit) {
        this.authentication = Objects.requireNonNull(authentication, "authentication must not be null");
        this.verificationCodes = Objects.requireNonNull(verificationCodes, "verificationCodes must not be null");
        this.sessions = Objects.requireNonNull(sessions, "sessions must not be null");
        this.accounts = Objects.requireNonNull(accounts, "accounts must not be null");
        this.rateLimiter = Objects.requireNonNull(rateLimiter, "rateLimiter must not be null");
        this.loginRateLimit = Objects.requireNonNull(loginRateLimit, "loginRateLimit must not be null");
    }

    public AuthenticatedSession login(String loginName, String password) {
        String normalizedLoginName = LoginName.of(loginName).value();
        if (!rateLimiter.tryAcquire("login:" + normalizedLoginName, loginRateLimit)) {
            throw new TooManyRequestsException("LOGIN_RATE_LIMITED", "too many login attempts");
        }
        AuthenticationResult result = authentication.authenticatePassword(normalizedLoginName, password);
        return login(result);
    }

    public void requestLoginCode(CodeChannel channel, String subject) {
        verificationCodes.requestCode(channel, subject);
    }

    public AuthenticatedSession loginByCode(CodeChannel channel, String subject, String code) {
        String normalized = channel.normalizeSubject(subject);
        if (!rateLimiter.tryAcquire("login:" + channel.provider() + ":" + normalized, loginRateLimit)) {
            throw new TooManyRequestsException("LOGIN_RATE_LIMITED", "too many login attempts");
        }
        AuthenticationResult result = authentication.authenticateCode(channel, normalized, code);
        return login(result);
    }

    public CurrentSession current() {
        SessionInfo session = sessions.require();
        LocalAccountRef account = accounts.findAccount(Long.parseLong(session.loginId()))
                .orElseThrow(SessionService::loginRequired);
        return new CurrentSession(session, account);
    }

    public void logout() {
        sessions.require();
        sessions.logout();
    }

    private AuthenticatedSession login(AuthenticationResult result) {
        sessions.login(Long.toString(result.account().id()));
        SessionInfo session = sessions.current()
                .orElseThrow(() -> new IllegalStateException("the login session was not created"));
        return new AuthenticatedSession(result, session);
    }

    private static UnauthorizedException loginRequired() {
        return new UnauthorizedException(SessionErrorCodes.LOGIN_REQUIRED, "login required");
    }
}