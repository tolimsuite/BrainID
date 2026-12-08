package cn.tolim.brainid.core.session.login;

import java.util.Optional;

import cn.dev33.satoken.stp.StpUtil;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.core.session.error.SessionErrorCodes;
import cn.tolim.brainid.core.session.token.SessionInfo;

public final class LoginSessions {

    private static final String TENANT_CODE_KEY = "tenantCode";

    public void login(String loginId) {
        requireLoginId(loginId);
        StpUtil.login(loginId);
    }

    public void setTenantCode(String tenantCode) {
        StpUtil.getSession().set(TENANT_CODE_KEY, tenantCode);
    }

    public String tenantCode() {
        Object value = StpUtil.getSession().get(TENANT_CODE_KEY);
        return value == null ? null : String.valueOf(value);
    }

    public void logout() {
        StpUtil.logout();
    }

    public void logoutAll(String loginId) {
        requireLoginId(loginId);
        StpUtil.logout(loginId);
    }

    public void kickout(String loginId) {
        requireLoginId(loginId);
        StpUtil.kickout(loginId);
    }

    public void revokeToken(String tokenValue) {
        requireTokenValue(tokenValue);
        StpUtil.logoutByTokenValue(tokenValue.strip());
    }

    public void kickoutToken(String tokenValue) {
        requireTokenValue(tokenValue);
        StpUtil.kickoutByTokenValue(tokenValue.strip());
    }

    public boolean isLoggedIn() {
        return StpUtil.isLogin();
    }

    public boolean isLoggedIn(String loginId) {
        requireLoginId(loginId);
        return StpUtil.isLogin(loginId);
    }

    public Optional<String> tokenByLoginId(String loginId) {
        requireLoginId(loginId);
        return Optional.ofNullable(StpUtil.getTokenValueByLoginId(loginId))
                .filter(token -> !token.isBlank());
    }

    public Optional<SessionInfo> current() {
        if (!StpUtil.isLogin()) {
            return Optional.empty();
        }
        return Optional.of(SessionInfo.from(StpUtil.getTokenInfo()));
    }

    public Optional<String> currentTokenValue() {
        if (!StpUtil.isLogin()) {
            return Optional.empty();
        }
        return Optional.of(StpUtil.getTokenValueNotCut());
    }

    public SessionInfo require() {
        SessionInfo session = current().orElseThrow(LoginSessions::loginRequired);
        return session;
    }

    public String requireLoginId() {
        SessionInfo session = require();
        return session.loginId();
    }

    private static UnauthorizedException loginRequired() {
        return new UnauthorizedException(SessionErrorCodes.LOGIN_REQUIRED, "login required");
    }

    private static void requireLoginId(String loginId) {
        if (loginId == null || loginId.isBlank()) {
            throw new IllegalArgumentException("loginId must not be blank");
        }
    }

    private static void requireTokenValue(String tokenValue) {
        if (tokenValue == null || tokenValue.isBlank()) {
            throw new IllegalArgumentException("tokenValue must not be blank");
        }
    }
}