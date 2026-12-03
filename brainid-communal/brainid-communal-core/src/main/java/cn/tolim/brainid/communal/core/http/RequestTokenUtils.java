package cn.tolim.brainid.communal.core.http;


import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;


public class RequestTokenUtils {

    public static String TOKEN = "token";

    public static String ACCESS_TOKEN = "access_token";

    public static String resolveAccessToken(HttpServletRequest request) {
        String accessToken = request.getParameter(ACCESS_TOKEN);

        if (StringUtils.isBlank(accessToken)) {
            accessToken = request.getParameter(TOKEN);
        }

        if (StringUtils.isBlank(accessToken)) {
            accessToken = AuthorizationHeaderUtils.resolveBearer(request);
        }

        return accessToken;
    }

}
