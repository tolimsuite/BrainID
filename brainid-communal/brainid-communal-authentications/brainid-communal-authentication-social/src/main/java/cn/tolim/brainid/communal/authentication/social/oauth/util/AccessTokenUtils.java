package cn.tolim.brainid.communal.authentication.social.oauth.util;

import java.nio.charset.StandardCharsets;
import cn.tolim.brainid.communal.crypto.codec.Base64Utils;

public final class AccessTokenUtils {

    private static final String BEARER = "Bearer ";
    private static final String BASIC = "Basic ";
    private static final String OAUTH2 = "OAuth2 ";
    private static final String TOKEN = "token ";

    private AccessTokenUtils() {
    }

    private static String create(String prefix, String accessToken) {
        return prefix + accessToken;
    }

    public static String basic(String accessToken) {
        return create(BASIC, accessToken);
    }

    public static String basic(String clientId, String clientSecret) {
        String token = Base64Utils.encode((clientId + ":" + clientSecret).getBytes(StandardCharsets.UTF_8));
        return basic(token);
    }

    public static String bearer(String accessToken) {
        return create(BEARER, accessToken);
    }

    public static String oauth2(String accessToken) {
        return create(OAUTH2, accessToken);
    }

    public static String token(String accessToken) {
        return create(TOKEN, accessToken);
    }
}
