package cn.tolim.brainid.authentication.web.session;

import java.util.Objects;

import cn.tolim.brainid.core.identity.account.LocalAccountRef;
import cn.tolim.brainid.core.session.token.SessionInfo;

public record CurrentSession(SessionInfo session, LocalAccountRef account, String tenantCode) {

    public CurrentSession {
        Objects.requireNonNull(session, "session must not be null");
        Objects.requireNonNull(account, "account must not be null");
    }
}