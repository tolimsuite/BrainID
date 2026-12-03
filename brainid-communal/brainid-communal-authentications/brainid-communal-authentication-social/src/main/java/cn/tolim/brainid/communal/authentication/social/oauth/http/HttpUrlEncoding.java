package cn.tolim.brainid.communal.authentication.social.oauth.http;

import cn.tolim.brainid.communal.authentication.social.oauth.exception.AuthHttpException;
import org.apache.commons.lang3.StringUtils;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public final class HttpUrlEncoding {

    private HttpUrlEncoding() {
    }

    public static String encode(String value) {
        if (value == null) {
            return "";
        }
        String encoded = URLEncoder.encode(value, StandardCharsets.UTF_8);
        return encoded.replace("+", "%20").replace("*", "%2A").replace("~", "%7E").replace("/", "%2F");
    }

    public static String decode(String url) {
        if (StringUtils.isEmpty(url)) {
            return url;
        }
        try {
            return URLDecoder.decode(url, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            throw new AuthHttpException("Invalid URL-encoded value: " + url, e);
        }
    }
}
