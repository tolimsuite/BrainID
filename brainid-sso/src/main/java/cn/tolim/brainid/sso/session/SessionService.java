package cn.tolim.brainid.sso.session;

import java.util.Objects;

import cn.tolim.brainid.authentication.core.domain.AuthenticationResult;
import cn.tolim.brainid.authentication.core.service.AuthenticationService;
import cn.tolim.brainid.communal.core.error.TooManyRequestsException;
import cn.tolim.brainid.communal.ratelimit.limit.RateLimitPolicy;
import cn.tolim.brainid.communal.ratelimit.limit.RateLimiter;
import cn.tolim.brainid.core.identity.domain.LoginName;
import cn.tolim.brainid.core.session.login.LoginSessions;
import cn.tolim.brainid.core.session.token.SessionInfo;

public final class SessionService {

    private final AuthenticationService authentication;
    private final LoginSessions sessions;
    private final RateLimiter rateLimiter;
    private final RateLimitPolicy loginRateLimit;

    public SessionService(
            AuthenticationService authentication,
            LoginSessions sessions,
            RateLimiter rateLimiter,
            RateLimitPolicy loginRateLimit) {
        this.authentication = Objects.requireNonNull(authentication, "authentication must not be null");
        this.sessions = Objects.requireNonNull(sessions, "sessions must not be null");
        this.rateLimiter = Objects.requireNonNull(rateLimiter, "rateLimiter must not be null");
        this.loginRateLimit = Objects.requireNonNull(loginRateLimit, "loginRateLimit must not be null");
    }

    public AuthenticatedSession login(String loginName, String password) {
        String normalizedLoginName = LoginName.of(loginName).value();
        if (!rateLimiter.tryAcquire("login:" + normalizedLoginName, loginRateLimit)) {
            throw new TooManyRequestsException("LOGIN_RATE_LIMITED", "too many login attempts");
        }
        AuthenticationResult result = authentication.authenticatePassword(normalizedLoginName, password);
        sessions.login(Long.toString(result.account().id()));
        SessionInfo session = sessions.current()
                .orElseThrow(() -> new IllegalStateException("the login session was not created"));
        return new AuthenticatedSession(result, session);
    }

    public SessionInfo current() {
        return sessions.require();
    }

    public void logout() {
        sessions.require();
        sessions.logout();
    }
}