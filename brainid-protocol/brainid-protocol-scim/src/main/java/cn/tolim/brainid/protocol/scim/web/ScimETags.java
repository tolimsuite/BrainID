package cn.tolim.brainid.protocol.scim.web;

import cn.tolim.brainid.protocol.scim.error.ScimException;

public final class ScimETags {

    private static final String WEAK_PREFIX = "W/";

    public static String version(int version) {
        return WEAK_PREFIX + '"' + Integer.toString(version) + '"';
    }

    public static Integer expectedVersion(String ifMatchHeader) {
        if (ifMatchHeader == null || ifMatchHeader.isBlank()) {
            return null;
        }
        String value = ifMatchHeader.strip();
        if ("*".equals(value)) {
            return null;
        }
        if (value.startsWith(WEAK_PREFIX)) {
            value = value.substring(WEAK_PREFIX.length()).strip();
        }
        if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            value = value.substring(1, value.length() - 1);
        }
        try {
            return Integer.valueOf(value);
        } catch (NumberFormatException e) {
            throw ScimException.invalidValue("If-Match header is not a valid entity tag: " + ifMatchHeader);
        }
    }

    private ScimETags() {
    }
}