package cn.tolim.brainid.communal.protocol.oauth20.provider.token;

import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2AccessToken;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;

import java.util.Map;

public interface AccessTokenConverter {

    final String AUD = "aud";

    final String CLIENT_ID = "client_id";

    final String EXP = "exp";

    final String JTI = "jti";

    final String GRANT_TYPE = "grant_type";

    final String ATI = "ati";

    final String SCOPE = OAuth2AccessToken.SCOPE;

    final String AUTHORITIES = "authorities";

    Map<String, ?> convertAccessToken(OAuth2AccessToken token, OAuth2Authentication authentication);

    OAuth2AccessToken extractAccessToken(String value, Map<String, ?> map);

    OAuth2Authentication extractAuthentication(Map<String, ?> map);

}
