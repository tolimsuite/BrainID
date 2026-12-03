package cn.tolim.brainid.oauth.authorization;

import org.springframework.security.core.AuthenticationException;

public class SessionTerminatedException extends AuthenticationException {

    private static final long serialVersionUID = 1L;

    public SessionTerminatedException(String message) {
        super(message);
    }
}
