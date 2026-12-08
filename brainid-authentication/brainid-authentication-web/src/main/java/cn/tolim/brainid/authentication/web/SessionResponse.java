package cn.tolim.brainid.authentication.web;

import cn.tolim.brainid.core.identity.account.LocalAccountRef;
import cn.tolim.brainid.core.session.token.SessionInfo;

public record SessionResponse(
        String loginId,
        String loginType,
        String tokenName,
        String tokenValue,
        long tokenTimeout,
        long sessionTimeout,
        long tokenActiveTimeout,
        String loginName,
        String displayName,
        String tenantCode) {

    public static SessionResponse from(SessionInfo session, LocalAccountRef account, String tenantCode) {
        return new SessionResponse(
                session.loginId(),
                session.loginType(),
                session.tokenName(),
                session.tokenValue(),
                session.tokenTimeout(),
                session.sessionTimeout(),
                session.tokenActiveTimeout(),
                account.loginName(),
                account.displayName(),
                tenantCode);
    }
}