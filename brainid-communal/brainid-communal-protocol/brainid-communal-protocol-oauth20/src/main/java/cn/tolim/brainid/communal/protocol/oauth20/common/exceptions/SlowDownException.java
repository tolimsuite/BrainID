package cn.tolim.brainid.communal.protocol.oauth20.common.exceptions;

@SuppressWarnings("serial")
public class SlowDownException extends OAuth2Exception {

    public SlowDownException(String msg) {
        super(msg);
    }

    @Override
    public String getOAuth2ErrorCode() {
        return "slow_down";
    }
}