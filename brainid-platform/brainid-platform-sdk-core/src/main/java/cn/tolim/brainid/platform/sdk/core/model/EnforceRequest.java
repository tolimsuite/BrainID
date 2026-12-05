package cn.tolim.brainid.platform.sdk.core.model;

import java.util.Map;

public record EnforceRequest(
        String sub,
        String dom,
        String obj,
        String act,
        Map<String, Object> context) {

    public EnforceRequest {
        requireText(sub, "sub");
        requireText(dom, "dom");
        requireText(obj, "obj");
        requireText(act, "act");
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " is required");
        }
    }
}