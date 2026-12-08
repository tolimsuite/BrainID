package cn.tolim.brainid.authentication.web.session;

import java.util.Objects;

import cn.tolim.brainid.authentication.core.domain.AuthenticationResult;
import cn.tolim.brainid.core.session.token.SessionInfo;

public record AuthenticatedSession(AuthenticationResult authentication, SessionInfo session, String tenantCode) {

    public AuthenticatedSession {
        Objects.requireNonNull(authentication, "authentication must not be null");
        Objects.requireNonNull(session, "session must not be null");
    }
}