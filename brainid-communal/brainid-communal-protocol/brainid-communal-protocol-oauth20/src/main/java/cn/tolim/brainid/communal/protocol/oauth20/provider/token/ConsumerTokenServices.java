package cn.tolim.brainid.communal.protocol.oauth20.provider.token;

public interface ConsumerTokenServices {

    boolean revokeToken(String tokenValue);

}
