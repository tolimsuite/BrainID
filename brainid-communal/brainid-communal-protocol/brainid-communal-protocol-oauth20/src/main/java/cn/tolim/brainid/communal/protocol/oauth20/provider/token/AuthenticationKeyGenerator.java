package cn.tolim.brainid.communal.protocol.oauth20.provider.token;

import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;

public interface AuthenticationKeyGenerator {

    String extractKey(OAuth2Authentication authentication);

}
