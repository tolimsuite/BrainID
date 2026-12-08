package cn.tolim.brainid.communal.context.trace;

import java.util.Optional;
import java.util.regex.Pattern;

public record Traceparent(String traceId, String parentId, boolean sampled) {

    private static final String VERSION = "00";
    private static final Pattern PARENT_ID_PATTERN = Pattern.compile("[0-9a-f]{16}");

    public Traceparent {
        if (!TraceIds.isValid(traceId)) {
            throw new IllegalArgumentException("traceId must be 32 lowercase hexadecimal characters: " + traceId);
        }
        if (parentId == null || !PARENT_ID_PATTERN.matcher(parentId).matches()) {
            throw new IllegalArgumentException("parentId must be 16 lowercase hexadecimal characters: " + parentId);
        }
        if (parentId.chars().allMatch(value -> value == '0')) {
            throw new IllegalArgumentException("parentId must not be all zeros");
        }
    }

    public static Optional<Traceparent> fromHeader(String header) {
        if (header == null || header.isBlank()) {
            return Optional.empty();
        }
        String[] parts = header.strip().split("-", -1);
        if (parts.length != 4 || !VERSION.equals(parts[0])) {
            return Optional.empty();
        }
        if (!TraceIds.isValid(parts[1]) || !PARENT_ID_PATTERN.matcher(parts[2]).matches()) {
            return Optional.empty();
        }
        if (parts[2].chars().allMatch(value -> value == '0')) {
            return Optional.empty();
        }
        return switch (parts[3]) {
            case "01" -> Optional.of(new Traceparent(parts[1], parts[2], true));
            case "00" -> Optional.of(new Traceparent(parts[1], parts[2], false));
            default -> Optional.empty();
        };
    }

    public String header() {
        return VERSION + "-" + traceId + "-" + parentId + "-" + (sampled ? "01" : "00");
    }
}