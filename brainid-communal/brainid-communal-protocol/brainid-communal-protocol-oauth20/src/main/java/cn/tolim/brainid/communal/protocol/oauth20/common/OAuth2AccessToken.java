package cn.tolim.brainid.communal.protocol.oauth20.common;

import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.OAuth2Exception;

import java.io.Serializable;
import java.util.Date;
import java.util.Map;
import java.util.Set;

@com.fasterxml.jackson.databind.annotation.JsonSerialize(using = OAuth2AccessTokenJackson2Serializer.class)
@com.fasterxml.jackson.databind.annotation.JsonDeserialize(using = OAuth2AccessTokenJackson2Deserializer.class)

public interface OAuth2AccessToken extends Serializable {

    public static String BEARER_TYPE = "Bearer";

    public static String OAUTH2_TYPE = "OAuth2";

    public static String ACCESS_TOKEN = "access_token";

    public static String TOKEN_TYPE = "token_type";

    public static String EXPIRES_IN = "expires_in";

    public static String REFRESH_TOKEN = "refresh_token";

    public static String SCOPE = "scope";

    public static String ERROR = "error";

    public static String ERROR_DESCRIPTION = "error_description";

    Map<String, Object> getAdditionalInformation();

    Set<String> getScope();

    OAuth2RefreshToken getRefreshToken();

    String getTokenType();

    OAuth2Exception getOAuth2Exception();

    boolean isExpired();

    Date getExpiration();

    int getExpiresIn();

    String getValue();

}
