package cn.tolim.brainid.communal.authentication.social.oauth.http;

import java.util.HashMap;
import java.util.Map;

public class HttpHeader {

    private Map<String, String> headers;

    public HttpHeader() {
        this.headers = new HashMap<>(10);
    }

    public HttpHeader(Map<String, String> headers) {
        this.headers = headers == null ? new HashMap<>(10) : new HashMap<>(headers);
    }

    public static Builder builder() {
        return new Builder();
    }

    public Map<String, String> getHeaders() {
        return headers;
    }

    public void setHeaders(Map<String, String> headers) {
        this.headers = headers == null ? new HashMap<>(10) : new HashMap<>(headers);
    }

    public HttpHeader add(String key, String value) {
        headers.put(key, value);
        return this;
    }

    public HttpHeader addAll(Map<String, String> values) {
        if (values != null) {
            headers.putAll(values);
        }
        return this;
    }

    public static final class Builder {
        private final Map<String, String> headers = new HashMap<>(10);

        private Builder() {
        }

        public Builder header(String key, String value) {
            headers.put(key, value);
            return this;
        }

        public Builder headers(Map<String, String> values) {
            if (values != null) {
                headers.putAll(values);
            }
            return this;
        }

        public HttpHeader build() {
            return new HttpHeader(headers);
        }
    }
}
