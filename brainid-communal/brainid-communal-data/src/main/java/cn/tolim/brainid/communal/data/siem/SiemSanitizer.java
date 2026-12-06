package cn.tolim.brainid.communal.data.siem;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class SiemSanitizer {

    public static final String MASKED_VALUE = "***";

    private static final ObjectMapper MAPPER = JsonMapper.builder().build();

    private static final List<String> SENSITIVE_TERMS = List.of(
            "password", "passwd", "pwd", "secret", "token", "credential", "apikey",
            "privatekey", "authorization", "cookie");

    private SiemSanitizer() {
    }

    public static String mask(String payload) {
        if (payload == null || payload.isBlank()) {
            return "{}";
        }
        try {
            Object masked = maskedValue(MAPPER.readValue(payload, Object.class));
            return MAPPER.writeValueAsString(masked);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("SIEM event payload is not valid JSON", exception);
        }
    }

    private static Object maskedValue(Object value) {
        if (value == null) {
            return null;
        }
        return switch (value) {
            case Map<?, ?> map -> {
                Map<String, Object> masked = new LinkedHashMap<>();
                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    String key = String.valueOf(entry.getKey());
                    masked.put(key, sensitive(key) ? MASKED_VALUE : maskedValue(entry.getValue()));
                }
                yield masked;
            }
            case Iterable<?> items -> {
                List<Object> masked = new ArrayList<>();
                for (Object item : items) {
                    masked.add(maskedValue(item));
                }
                yield masked;
            }
            default -> value;
        };
    }

    private static boolean sensitive(String key) {
        String normalized = key.toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
        return SENSITIVE_TERMS.stream().anyMatch(normalized::contains);
    }
}