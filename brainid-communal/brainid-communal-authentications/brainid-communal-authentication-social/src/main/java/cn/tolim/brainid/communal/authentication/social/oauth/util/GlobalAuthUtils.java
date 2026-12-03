package cn.tolim.brainid.communal.authentication.social.oauth.util;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import org.apache.commons.lang3.StringUtils;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import cn.tolim.brainid.communal.crypto.codec.Base64Utils;

public final class GlobalAuthUtils {

    private GlobalAuthUtils() {
    }

    public static String generateDingTalkSignature(String secretKey, String timestamp) {
        byte[] signature = sign(secretKey.getBytes(StandardCharsets.UTF_8),
                timestamp.getBytes(StandardCharsets.UTF_8));
        return urlEncode(new String(Base64Utils.encode(signature, false), StandardCharsets.UTF_8));
    }

    private static byte[] sign(byte[] key, byte[] data) {
        return CryptoFacade.hmac("HmacSHA256", key, data);
    }

    public static String urlEncode(String value) {
        if (value == null) {
            return "";
        }
        String encoded = URLEncoder.encode(value, StandardCharsets.UTF_8);
        return encoded.replace("+", "%20").replace("*", "%2A").replace("~", "%7E").replace("/", "%2F");
    }

    public static String urlDecode(String value) {
        if (value == null) {
            return "";
        }
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    public static boolean isHttpProtocol(String url) {
        if (StringUtils.isEmpty(url)) {
            return false;
        }
        return url.startsWith("http://") || url.startsWith("http%3A%2F%2F");
    }

    public static boolean isHttpsProtocol(String url) {
        if (StringUtils.isEmpty(url)) {
            return false;
        }
        return url.startsWith("https://") || url.startsWith("https%3A%2F%2F");
    }
}
