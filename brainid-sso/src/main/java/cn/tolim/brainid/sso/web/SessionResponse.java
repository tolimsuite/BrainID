package cn.tolim.brainid.sso.web;

import cn.tolim.brainid.core.session.token.SessionInfo;

public record SessionResponse(
        String loginId,
        String loginType,
        String tokenName,
        String tokenValue,
        long tokenTimeout,
        long sessionTimeout,
        long tokenActiveTimeout) {

    public static SessionResponse from(SessionInfo session) {
        return new SessionResponse(
                session.loginId(),
                session.loginType(),
                session.tokenName(),
                session.tokenValue(),
                session.tokenTimeout(),
                session.sessionTimeout(),
                session.tokenActiveTimeout());
    }
}