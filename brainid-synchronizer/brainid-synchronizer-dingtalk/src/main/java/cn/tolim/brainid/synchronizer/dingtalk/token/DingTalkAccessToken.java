package cn.tolim.brainid.synchronizer.dingtalk.token;

import java.time.Instant;

public record DingTalkAccessToken(String value, Instant expiresAt) {

    public DingTalkAccessToken {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("value must not be blank");
        }
        if (expiresAt == null) {
            throw new IllegalArgumentException("expiresAt must not be null");
        }
    }

    @Override
    public String toString() {
        return "DingTalkAccessToken[expiresAt=" + expiresAt + "]";
    }
}