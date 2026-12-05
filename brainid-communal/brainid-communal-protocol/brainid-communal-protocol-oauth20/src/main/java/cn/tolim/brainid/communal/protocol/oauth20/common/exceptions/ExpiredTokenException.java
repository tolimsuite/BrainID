package cn.tolim.brainid.communal.protocol.oauth20.common.exceptions;

@SuppressWarnings("serial")
public class ExpiredTokenException extends OAuth2Exception {

    public ExpiredTokenException(String msg) {
        super(msg);
    }

    @Override
    public String getOAuth2ErrorCode() {
        return "expired_token";
    }
}