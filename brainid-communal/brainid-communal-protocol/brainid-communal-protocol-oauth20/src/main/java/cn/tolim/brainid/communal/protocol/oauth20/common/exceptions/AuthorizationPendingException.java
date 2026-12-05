package cn.tolim.brainid.communal.protocol.oauth20.common.exceptions;

@SuppressWarnings("serial")
public class AuthorizationPendingException extends OAuth2Exception {

    public AuthorizationPendingException(String msg) {
        super(msg);
    }

    @Override
    public String getOAuth2ErrorCode() {
        return "authorization_pending";
    }
}