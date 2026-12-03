package cn.tolim.brainid.communal.authentication.social.oauth.util;

import java.util.Locale;
import java.util.UUID;

public final class AuthStateUtils {

    private AuthStateUtils() {
    }

    public static String createState() {
        return UuidUtils.getUUID();
    }

    public static String createRandomState() {
        return UUID.randomUUID().toString().toLowerCase(Locale.ROOT).replace("-", "");
    }
}
