package cn.tolim.brainid.protocol.oauth2.audit;

import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;

public final class ProtocolAuthenticationFailureEvent extends AbstractAuthenticationFailureEvent {

    public ProtocolAuthenticationFailureEvent(Authentication authentication, AuthenticationException exception) {
        super(authentication, exception);
    }
}