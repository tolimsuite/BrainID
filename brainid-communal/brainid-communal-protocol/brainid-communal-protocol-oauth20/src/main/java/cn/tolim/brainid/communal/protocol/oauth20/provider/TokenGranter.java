package cn.tolim.brainid.communal.protocol.oauth20.provider;

import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2AccessToken;

public interface TokenGranter {

    OAuth2AccessToken grant(String grantType, TokenRequest tokenRequest);

}
