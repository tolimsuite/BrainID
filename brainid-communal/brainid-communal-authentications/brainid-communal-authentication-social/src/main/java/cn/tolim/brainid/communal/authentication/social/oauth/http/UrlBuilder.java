package cn.tolim.brainid.communal.authentication.social.oauth.http;

import cn.tolim.brainid.communal.authentication.social.oauth.exception.AuthException;
import cn.tolim.brainid.communal.authentication.social.oauth.util.MapUtil;
import org.apache.commons.lang3.StringUtils;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public class UrlBuilder {

    private final Map<String, String> params = new LinkedHashMap<>(7);
    private final String baseUrl;

    public UrlBuilder(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public static UrlBuilder fromBaseUrl(String baseUrl) {
        return new UrlBuilder(baseUrl);
    }

    public Map<String, String> getReadOnlyParams() {
        return Collections.unmodifiableMap(params);
    }

    public UrlBuilder queryParam(String key, Object value) {
        if (StringUtils.isEmpty(key)) {
            throw new AuthException("Parameter name must not be empty");
        }
        this.params.put(key, value == null ? null : value.toString());
        return this;
    }

    public UrlBuilder queryParams(Map<String, String> values) {
        if (values == null || values.isEmpty()) {
            throw new AuthException("Parameter map must not be empty");
        }
        this.params.putAll(values);
        return this;
    }

    public String build() {
        return build(false);
    }

    public String build(boolean encode) {
        if (params.isEmpty()) {
            return baseUrl;
        }
        String prefix;
        if (baseUrl.endsWith("?") || baseUrl.endsWith("&")) {
            prefix = baseUrl;
        } else {
            prefix = baseUrl + (baseUrl.contains("?") ? "&" : "?");
        }
        return prefix + MapUtil.parseMapToString(params, encode);
    }
}
