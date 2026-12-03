package cn.tolim.brainid.communal.protocol.oauth20.common.exceptions;

import org.springframework.security.authentication.InsufficientAuthenticationException;

@SuppressWarnings("serial")
public class UnapprovedClientAuthenticationException extends InsufficientAuthenticationException {

    public UnapprovedClientAuthenticationException(String msg) {
        super(msg);
    }

    public UnapprovedClientAuthenticationException(String msg, Throwable t) {
        super(msg, t);
    }
}
