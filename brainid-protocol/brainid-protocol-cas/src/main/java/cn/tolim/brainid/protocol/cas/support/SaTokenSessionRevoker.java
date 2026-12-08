package cn.tolim.brainid.protocol.cas.support;

import java.util.Optional;

import cn.tolim.brainid.protocol.cas.service.CasSessionRevoker;
import cn.tolim.brainid.core.session.login.LoginSessions;
import cn.tolim.brainid.core.session.token.SessionInfo;

public final class SaTokenSessionRevoker implements CasSessionRevoker {

    private final LoginSessions sessions;

    public SaTokenSessionRevoker(LoginSessions sessions) {
        this.sessions = sessions;
    }

    @Override
    public Optional<String> revokeCurrent() {
        Optional<String> loginId = sessions.current().map(SessionInfo::loginId);
        sessions.logout();
        return loginId;
    }
}