package cn.tolim.brainid.communal.protocol.oauth20.common.exceptions;

@SuppressWarnings("serial")
public class UnauthorizedClientException extends ClientAuthenticationException {

    public UnauthorizedClientException(String msg, Throwable t) {
        super(msg, t);
    }

    public UnauthorizedClientException(String msg) {
        super(msg);
    }

    @Override
    public int getHttpErrorCode() {
        return 401;
    }

    @Override
    public String getOAuth2ErrorCode() {
        return "unauthorized_client";
    }
}
