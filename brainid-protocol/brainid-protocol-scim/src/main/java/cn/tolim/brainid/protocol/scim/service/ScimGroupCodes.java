package cn.tolim.brainid.protocol.scim.service;

import java.util.Locale;

final class ScimGroupCodes {

    private static final int MAX_CODE_LENGTH = 64;

    static String code(String displayName) {
        String normalized = displayName.strip().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9_-]+", "-")
                .replaceAll("^-+|-+$", "");
        if (normalized.isEmpty()) {
            return "group";
        }
        String truncated = normalized.length() > MAX_CODE_LENGTH
                ? normalized.substring(0, MAX_CODE_LENGTH)
                : normalized;
        return truncated.replaceAll("-+$", "");
    }

    private ScimGroupCodes() {
    }
}