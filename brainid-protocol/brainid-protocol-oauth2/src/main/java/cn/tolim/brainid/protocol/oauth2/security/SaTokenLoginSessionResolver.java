package cn.tolim.brainid.protocol.oauth2.security;

import java.time.Instant;
import java.util.Optional;

import cn.dev33.satoken.session.SaSession;
import cn.dev33.satoken.stp.StpUtil;

public final class SaTokenLoginSessionResolver implements LoginSessionResolver {

    @Override
    public Optional<LoginSession> resolve(String tokenValue) {
        Object loginId = StpUtil.getLoginIdByToken(tokenValue);
        if (loginId == null) {
            return Optional.empty();
        }
        SaSession accountSession = StpUtil.getSessionByLoginId(loginId, false);
        // the account session can be absent when Sa-Token runs without account sessions; the token stays valid
        Instant authenticatedAt = accountSession != null
                ? Instant.ofEpochMilli(accountSession.getCreateTime())
                : Instant.now();
        return Optional.of(new LoginSession(String.valueOf(loginId), authenticatedAt));
    }

    @Override
    public void logout(String tokenValue) {
        StpUtil.logoutByTokenValue(tokenValue);
    }
}