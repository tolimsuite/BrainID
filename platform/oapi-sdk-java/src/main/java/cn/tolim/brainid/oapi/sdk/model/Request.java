package cn.tolim.brainid.oapi.sdk.model;

import cn.tolim.brainid.oapi.sdk.crypto.UrlCodec;
import cn.tolim.brainid.oapi.sdk.error.InvalidRequest;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Framework-neutral HTTP request abstraction consumed by protocol endpoints and adapters.
 */
public final class Request {
    private final String method;
    private final String path;
    private final Map<String, List<String>> headers;
    private final Map<String, String> query;
    private final byte[] body;

    public Request(String method, String path, Map<String, ?> headers,
                          Map<String, String> query, byte[] body) {
        this.method = method == null ? "" : method.toUpperCase(Locale.ROOT);
        this.path = path == null ? "" : path;
        this.headers = normalizeHeaders(headers);
        this.query = query == null
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(query));
        this.body = body == null ? new byte[0] : Arrays.copyOf(body, body.length);
    }

    public static Builder builder() {
        return new Builder();
    }

    private static Map<String, List<String>> normalizeHeaders(Map<String, ?> input) {
        Map<String, List<String>> result = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        if (input == null) {
            return Collections.unmodifiableMap(result);
        }
        for (Map.Entry<String, ?> entry : input.entrySet()) {
            String name = entry.getKey();
            if (name == null) {
                continue;
            }
            Object value = entry.getValue();
            List<String> values = new ArrayList<>();
            if (value instanceof Iterable<?> iterable) {
                for (Object item : iterable) {
                    if (item != null) {
                        values.add(String.valueOf(item));
                    }
                }
            } else if (value != null && value.getClass().isArray()) {
                int length = java.lang.reflect.Array.getLength(value);
                for (int i = 0; i < length; i++) {
                    Object item = java.lang.reflect.Array.get(value, i);
                    if (item != null) {
                        values.add(String.valueOf(item));
                    }
                }
            } else if (value != null) {
                values.add(String.valueOf(value));
            }
            if (!values.isEmpty()) {
                String existingKey = findHeaderKey(result, name);
                if (existingKey != null) {
                    List<String> merged = new ArrayList<>(result.get(existingKey));
                    merged.addAll(values);
                    result.put(existingKey, Collections.unmodifiableList(merged));
                } else {
                    result.put(name, Collections.unmodifiableList(values));
                }
            }
        }
        return Collections.unmodifiableMap(result);
    }

    private static String findHeaderKey(Map<String, List<String>> headers, String name) {
        for (String key : headers.keySet()) {
            if (key.equalsIgnoreCase(name)) {
                return key;
            }
        }
        return null;
    }

    public String getMethod() {
        return method;
    }

    public String getPath() {
        return path;
    }

    public Map<String, List<String>> getHeaders() {
        return headers;
    }

    public List<String> getHeaderValues(String name) {
        List<String> values = headers.get(name);
        return values == null ? Collections.emptyList() : values;
    }

    public String getHeader(String name) {
        List<String> values = getHeaderValues(name);
        return values.isEmpty() ? null : values.get(0);
    }

    public String getCombinedHeader(String name) {
        List<String> values = getHeaderValues(name);
        if (values.isEmpty()) {
            return null;
        }
        return String.join(", ", values);
    }

    public String getCookieHeader() {
        List<String> values = getHeaderValues("Cookie");
        if (values.isEmpty()) {
            return null;
        }
        return String.join("; ", values);
    }

    public String getContentType() {
        return getHeader("Content-Type");
    }

    public Map<String, String> getQuery() {
        return query;
    }

    public String getQueryParam(String name) {
        return query.get(name);
    }

    public byte[] getBody() {
        return Arrays.copyOf(body, body.length);
    }

    public String getBodyText() {
        return new String(body, StandardCharsets.UTF_8);
    }

    public static final class Builder {
        private String method = "GET";
        private String path = "";
        private final Map<String, List<String>> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        private Map<String, String> query = new LinkedHashMap<>();
        private byte[] body = new byte[0];

        private Builder() {
        }

        public Builder method(String method) {
            this.method = method;
            return this;
        }

        public Builder path(String path) {
            this.path = path;
            return this;
        }

        public Builder query(Map<String, String> query) {
            this.query = query == null ? new LinkedHashMap<>() : new LinkedHashMap<>(query);
            return this;
        }

        public Builder rawQuery(String rawQuery) {
            try {
                this.query = new LinkedHashMap<>(UrlCodec.parseForm(rawQuery));
            } catch (IllegalArgumentException e) {
                throw new InvalidRequest("invalid query string");
            }
            return this;
        }

        public Builder headers(Map<String, ?> headers) {
            if (headers == null) {
                return this;
            }
            for (Map.Entry<String, ?> entry : headers.entrySet()) {
                if (entry.getKey() == null) {
                    continue;
                }
                Object value = entry.getValue();
                if (value instanceof Iterable<?> iterable) {
                    for (Object item : iterable) {
                        if (item != null) {
                            addHeader(entry.getKey(), String.valueOf(item));
                        }
                    }
                } else if (value != null && value.getClass().isArray()) {
                    int length = java.lang.reflect.Array.getLength(value);
                    for (int i = 0; i < length; i++) {
                        Object item = java.lang.reflect.Array.get(value, i);
                        if (item != null) {
                            addHeader(entry.getKey(), String.valueOf(item));
                        }
                    }
                } else if (value != null) {
                    addHeader(entry.getKey(), String.valueOf(value));
                }
            }
            return this;
        }

        public Builder header(String name, String value) {
            if (name != null && value != null) {
                addHeader(name, value);
            }
            return this;
        }

        public Builder contentType(String contentType) {
            return header("Content-Type", contentType);
        }

        private void addHeader(String name, String value) {
            String existingKey = findHeaderKey(headers, name);
            if (existingKey == null) {
                headers.put(name, new ArrayList<>(List.of(value)));
            } else {
                headers.get(existingKey).add(value);
            }
        }

        public Builder body(byte[] body) {
            this.body = body == null ? new byte[0] : Arrays.copyOf(body, body.length);
            return this;
        }

        public Builder body(String body) {
            this.body = body == null ? new byte[0] : body.getBytes(StandardCharsets.UTF_8);
            return this;
        }

        public Request build() {
            Map<String, List<String>> immutableHeaders = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            for (Map.Entry<String, List<String>> entry : headers.entrySet()) {
                immutableHeaders.put(entry.getKey(), Collections.unmodifiableList(new ArrayList<>(entry.getValue())));
            }
            return new Request(method, path, immutableHeaders, query, body);
        }
    }
}
