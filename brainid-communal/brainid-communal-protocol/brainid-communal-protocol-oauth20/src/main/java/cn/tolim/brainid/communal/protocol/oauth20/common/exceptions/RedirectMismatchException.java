package cn.tolim.brainid.communal.protocol.oauth20.common.exceptions;

@SuppressWarnings("serial")
public class RedirectMismatchException extends ClientAuthenticationException {

    public RedirectMismatchException(String msg, Throwable t) {
        super(msg, t);
    }

    public RedirectMismatchException(String msg) {
        super(msg);
    }

    @Override
    public String getOAuth2ErrorCode() {
        return "invalid_grant";
    }
}
