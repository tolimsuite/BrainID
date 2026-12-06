package cn.tolim.brainid.communal.data.audit.mask;

import cn.tolim.brainid.communal.core.error.ValidationException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public final class SensitiveDataMasker {

    public static final String MASKED_VALUE = "***";

    private static final ObjectMapper MAPPER = JsonMapper.builder().build();

    // Matching is a substring test on the normalized key so compound names such as clientSecret are masked too.
    private static final Set<String> SENSITIVE_TERMS = Set.of(
            "password", "passwd", "secret", "token", "authorization", "cookie",
            "privatekey", "credential", "apploginpassword", "tokenhash");

    private final List<Pattern> extraPatterns;

    public SensitiveDataMasker(Collection<String> extraRegexes) {
        this.extraPatterns = extraRegexes.stream()
                .filter(regex -> !regex.isBlank())
                .map(regex -> Pattern.compile(regex, Pattern.CASE_INSENSITIVE))
                .toList();
    }

    public Map<String, Object> mask(Map<String, ?> values) {
        return maskMap(values);
    }

    public String maskJson(String json) {
        try {
            Object masked = maskNested(MAPPER.readValue(json, Object.class));
            return MAPPER.writeValueAsString(masked);
        } catch (JsonProcessingException exception) {
            throw new ValidationException("AUDIT_PAYLOAD_INVALID",
                    "Audit payload cannot be masked because it is not valid JSON", exception);
        }
    }

    private Map<String, Object> maskMap(Map<?, ?> values) {
        Map<String, Object> masked = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : values.entrySet()) {
            String key = String.valueOf(entry.getKey());
            masked.put(key, maskValue(key, entry.getValue()));
        }
        return masked;
    }

    private Object maskNested(Object value) {
        return switch (value) {
            case Map<?, ?> map -> maskMap(map);
            case Iterable<?> items -> {
                List<Object> masked = new ArrayList<>();
                for (Object item : items) {
                    masked.add(maskNested(item));
                }
                yield masked;
            }
            default -> value;
        };
    }

    private Object maskValue(String key, Object value) {
        if (isSensitive(key)) {
            // A null value carries no secret, so it keeps its shape instead of turning into a mask marker.
            return value == null ? null : MASKED_VALUE;
        }
        return maskNested(value);
    }

    private boolean isSensitive(String key) {
        String normalized = normalize(key);
        for (String term : SENSITIVE_TERMS) {
            if (normalized.contains(term)) {
                return true;
            }
        }
        for (Pattern pattern : extraPatterns) {
            if (pattern.matcher(key).find()) {
                return true;
            }
        }
        return false;
    }

    private static String normalize(String key) {
        StringBuilder normalized = new StringBuilder(key.length());
        for (int index = 0; index < key.length(); index++) {
            char character = Character.toLowerCase(key.charAt(index));
            if (character >= 'a' && character <= 'z' || character >= '0' && character <= '9') {
                normalized.append(character);
            }
        }
        return normalized.toString();
    }
}