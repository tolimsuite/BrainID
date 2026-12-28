package cn.tolim.brainid.oapi.sdk.model;

import cn.tolim.brainid.oapi.sdk.crypto.Json;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Framework-neutral HTTP response returned by SDK protocol endpoints. */
public final class HttpResponse {
    private final int status;
    private final Map<String, List<String>> headers;
    private final byte[] body;

    public HttpResponse(int status, Map<String, ?> headers, byte[] body) {
        this.status = status;
        this.headers = normalizeHeaders(headers);
        this.body = body == null ? new byte[0] : Arrays.copyOf(body, body.length);
    }

    public static Builder builder(int status) {
        return new Builder(status);
    }

    public static HttpResponse json(int status, Object value) {
        return builder(status)
                .header("Content-Type", "application/json")
                .body(Json.stringifyBytes(value))
                .build();
    }

    private static Map<String, List<String>> normalizeHeaders(Map<String, ?> input) {
        Map<String, List<String>> result = new LinkedHashMap<>();
        if (input == null) {
            return Collections.emptyMap();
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
                    result.put(existingKey, merged);
                } else {
                    result.put(name, values);
                }
            }
        }
        Map<String, List<String>> immutable = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> entry : result.entrySet()) {
            immutable.put(entry.getKey(), Collections.unmodifiableList(new ArrayList<>(entry.getValue())));
        }
        return Collections.unmodifiableMap(immutable);
    }

    private static String findHeaderKey(Map<String, List<String>> headers, String name) {
        for (String key : headers.keySet()) {
            if (key.equalsIgnoreCase(name)) {
                return key;
            }
        }
        return null;
    }

    public int getStatus() {
        return status;
    }

    public Map<String, List<String>> getHeaders() {
        return headers;
    }

    public List<String> getHeaderValues(String name) {
        for (Map.Entry<String, List<String>> entry : headers.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(name)) {
                return entry.getValue();
            }
        }
        return Collections.emptyList();
    }

    public String getHeader(String name) {
        List<String> values = getHeaderValues(name);
        return values.isEmpty() ? null : values.get(0);
    }

    public byte[] getBody() {
        return Arrays.copyOf(body, body.length);
    }

    public String getBodyText() {
        return new String(body, StandardCharsets.UTF_8);
    }

    public static final class Builder {
        private final int status;
        private final Map<String, List<String>> headers = new LinkedHashMap<>();
        private byte[] body = new byte[0];

        private Builder(int status) {
            this.status = status;
        }

        public Builder header(String name, String value) {
            if (name == null || value == null) {
                return this;
            }
            String existingKey = findHeaderKey(headers, name);
            if (existingKey == null) {
                headers.put(name, new ArrayList<>(List.of(value)));
            } else {
                headers.get(existingKey).add(value);
            }
            return this;
        }

        public Builder body(byte[] body) {
            this.body = body == null ? new byte[0] : Arrays.copyOf(body, body.length);
            return this;
        }

        public Builder body(String body) {
            this.body = body == null ? new byte[0] : body.getBytes(StandardCharsets.UTF_8);
            return this;
        }

        public HttpResponse build() {
            return new HttpResponse(status, headers, body);
        }
    }
}
