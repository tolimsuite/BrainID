package cn.tolim.brainid.protocol.saml2.subject;

import java.util.Objects;

import cn.tolim.brainid.protocol.saml2.service.SamlSessionTerminator;
import cn.tolim.brainid.core.session.login.LoginSessions;

public final class SaTokenSamlSessionTerminator implements SamlSessionTerminator {

    private final LoginSessions sessions;

    public SaTokenSamlSessionTerminator(LoginSessions sessions) {
        this.sessions = Objects.requireNonNull(sessions, "sessions must not be null");
    }

    @Override
    public void terminateCurrentSession() {
        if (sessions.isLoggedIn()) {
            sessions.logout();
        }
    }
}