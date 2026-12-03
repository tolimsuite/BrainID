package cn.tolim.brainid.communal.protocol.oauth20.common.exceptions;

@SuppressWarnings("serial")
public class UnauthorizedUserException extends OAuth2Exception {

    public UnauthorizedUserException(String msg, Throwable t) {
        super(msg, t);
    }

    public UnauthorizedUserException(String msg) {
        super(msg);
    }

    @Override
    public int getHttpErrorCode() {
        return 401;
    }

    @Override
    public String getOAuth2ErrorCode() {
        return "unauthorized_user";
    }
}
