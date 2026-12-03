package cn.tolim.brainid.communal.protocol.oauth20.provider.code;

import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidGrantException;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;

public interface AuthorizationCodeServices {

    String createAuthorizationCode(OAuth2Authentication authentication);

    OAuth2Authentication consumeAuthorizationCode(String code)
            throws InvalidGrantException;

}
