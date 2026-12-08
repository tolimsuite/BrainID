package cn.tolim.brainid.sso.web;

import cn.tolim.brainid.authentication.core.domain.AuthenticationResult;
import cn.tolim.brainid.sso.session.AuthenticatedSession;

public record LoginResponse(
        SessionResponse session,
        long accountId,
        String loginName,
        String displayName,
        String method) {

    public static LoginResponse from(AuthenticatedSession authenticated) {
        AuthenticationResult result = authenticated.authentication();
        return new LoginResponse(
                SessionResponse.from(authenticated.session()),
                result.account().id(),
                result.account().loginName(),
                result.account().displayName(),
                result.method().name());
    }
}