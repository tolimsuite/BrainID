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
import cn.tolim.brainid.core.tenant.domain.Tenant;
import cn.tolim.brainid.core.tenant.domain.TenantCode;
import cn.tolim.brainid.core.tenant.domain.TenantMember;
import cn.tolim.brainid.core.tenant.domain.TenantMemberStatus;
import cn.tolim.brainid.core.tenant.domain.TenantStatus;
import cn.tolim.brainid.core.tenant.repository.TenantMemberRepository;
import cn.tolim.brainid.core.tenant.repository.TenantRepository;

public final class SessionService {

    private final AuthenticationService authentication;
    private final VerificationCodeFlow verificationCodes;
    private final LoginSessions sessions;
    private final LocalAccountDirectory accounts;
    private final TenantRepository tenants;
    private final TenantMemberRepository tenantMembers;
    private final RateLimiter rateLimiter;
    private final RateLimitPolicy loginRateLimit;

    public SessionService(
            AuthenticationService authentication,
            VerificationCodeFlow verificationCodes,
            LoginSessions sessions,
            LocalAccountDirectory accounts,
            TenantRepository tenants,
            TenantMemberRepository tenantMembers,
            RateLimiter rateLimiter,
            RateLimitPolicy loginRateLimit) {
        this.authentication = Objects.requireNonNull(authentication, "authentication must not be null");
        this.verificationCodes = Objects.requireNonNull(verificationCodes, "verificationCodes must not be null");
        this.sessions = Objects.requireNonNull(sessions, "sessions must not be null");
        this.accounts = Objects.requireNonNull(accounts, "accounts must not be null");
        this.tenants = Objects.requireNonNull(tenants, "tenants must not be null");
        this.tenantMembers = Objects.requireNonNull(tenantMembers, "tenantMembers must not be null");
        this.rateLimiter = Objects.requireNonNull(rateLimiter, "rateLimiter must not be null");
        this.loginRateLimit = Objects.requireNonNull(loginRateLimit, "loginRateLimit must not be null");
    }

    public AuthenticatedSession login(String loginName, String password, String tenantCode) {
        String normalizedLoginName = LoginName.of(loginName).value();
        String normalizedTenant = normalizeTenant(tenantCode);
        String rateKey = normalizedTenant == null
                ? "login:" + normalizedLoginName
                : "login:" + normalizedTenant + ":" + normalizedLoginName;
        if (!rateLimiter.tryAcquire(rateKey, loginRateLimit)) {
            throw new TooManyRequestsException("LOGIN_RATE_LIMITED", "too many login attempts");
        }
        AuthenticationResult result = authentication.authenticatePassword(normalizedLoginName, password);
        String sessionTenant = normalizedTenant == null
                ? null
                : requireTenantAccess(normalizedTenant, result.account().id());
        return login(result, sessionTenant);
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
        return login(result, null);
    }

    public CurrentSession current() {
        SessionInfo session = sessions.require();
        LocalAccountRef account = accounts.findAccount(Long.parseLong(session.loginId()))
                .orElseThrow(SessionService::loginRequired);
        return new CurrentSession(session, account, sessions.tenantCode());
    }

    public void logout() {
        sessions.require();
        sessions.logout();
    }

    private AuthenticatedSession login(AuthenticationResult result, String tenantCode) {
        sessions.login(Long.toString(result.account().id()));
        if (tenantCode != null) {
            sessions.setTenantCode(tenantCode);
        }
        SessionInfo session = sessions.current()
                .orElseThrow(() -> new IllegalStateException("the login session was not created"));
        return new AuthenticatedSession(result, session, tenantCode);
    }

    private String requireTenantAccess(String code, long accountId) {
        Tenant tenant = this.tenants.findByCode(new TenantCode(code))
                .orElseThrow(SessionService::tenantRejected);
        if (tenant.status() != TenantStatus.ACTIVE) {
            throw tenantRejected();
        }
        TenantMember member = this.tenantMembers.findByTenantAndAccount(tenant.id(), accountId)
                .orElseThrow(SessionService::tenantRejected);
        if (member.status() != TenantMemberStatus.ACTIVE) {
            throw tenantRejected();
        }
        return tenant.code().value();
    }

    private static String normalizeTenant(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return TenantCode.of(raw).value();
        } catch (IllegalArgumentException e) {
            throw tenantRejected();
        }
    }

    private static UnauthorizedException tenantRejected() {
        return new UnauthorizedException(
                SessionErrorCodes.TENANT_LOGIN_REJECTED,
                "tenant login was rejected");
    }

    private static UnauthorizedException loginRequired() {
        return new UnauthorizedException(SessionErrorCodes.LOGIN_REQUIRED, "login required");
    }
}