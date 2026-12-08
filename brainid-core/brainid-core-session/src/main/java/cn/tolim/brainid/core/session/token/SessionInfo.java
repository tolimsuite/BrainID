package cn.tolim.brainid.core.session.token;

import java.util.Objects;

import cn.dev33.satoken.stp.SaTokenInfo;

public record SessionInfo(
        String loginId,
        String loginType,
        String tokenName,
        String tokenValue,
        long tokenTimeout,
        long sessionTimeout,
        long tokenActiveTimeout) {

    public SessionInfo {
        if (loginId == null || loginId.isBlank()) {
            throw new IllegalArgumentException("loginId must not be blank");
        }
        Objects.requireNonNull(loginType, "loginType must not be null");
        if (tokenName == null || tokenName.isBlank()) {
            throw new IllegalArgumentException("tokenName must not be blank");
        }
        if (tokenValue == null || tokenValue.isBlank()) {
            throw new IllegalArgumentException("tokenValue must not be blank");
        }
    }

    public static SessionInfo from(SaTokenInfo info) {
        return new SessionInfo(
                String.valueOf(info.getLoginId()),
                info.getLoginType(),
                info.getTokenName(),
                info.getTokenValue(),
                info.getTokenTimeout(),
                info.getSessionTimeout(),
                info.getTokenActiveTimeout());
    }
}