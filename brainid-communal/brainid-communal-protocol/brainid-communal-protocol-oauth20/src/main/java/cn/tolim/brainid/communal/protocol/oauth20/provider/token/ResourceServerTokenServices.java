package cn.tolim.brainid.communal.protocol.oauth20.provider.token;

import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2AccessToken;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidTokenException;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;
import org.springframework.security.core.AuthenticationException;

public interface ResourceServerTokenServices {

    OAuth2Authentication loadAuthentication(String accessToken) throws AuthenticationException, InvalidTokenException;

    OAuth2AccessToken readAccessToken(String accessToken);

}
