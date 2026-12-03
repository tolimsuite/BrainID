package cn.tolim.brainid.communal.authentication.social.oauth.http;

import java.util.List;
import java.util.Map;

public class AdapterHttpResponse {

    private boolean success;
    private int code;
    private Map<String, List<String>> headers;
    private String body;
    private String error;

    public AdapterHttpResponse() {
    }

    public AdapterHttpResponse(boolean success, int code, Map<String, List<String>> headers,
                               String body, String error) {
        this.success = success;
        this.code = code;
        this.headers = headers;
        this.body = body;
        this.error = error;
    }

    public static Builder builder() {
        return new Builder();
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public Map<String, List<String>> getHeaders() {
        return headers;
    }

    public void setHeaders(Map<String, List<String>> headers) {
        this.headers = headers;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }

    public static final class Builder {
        private boolean success;
        private int code;
        private Map<String, List<String>> headers;
        private String body;
        private String error;

        private Builder() {
        }

        public Builder success(boolean success) {
            this.success = success;
            return this;
        }

        public Builder code(int code) {
            this.code = code;
            return this;
        }

        public Builder headers(Map<String, List<String>> headers) {
            this.headers = headers;
            return this;
        }

        public Builder body(String body) {
            this.body = body;
            return this;
        }

        public Builder error(String error) {
            this.error = error;
            return this;
        }

        public AdapterHttpResponse build() {
            return new AdapterHttpResponse(success, code, headers, body, error);
        }
    }
}
