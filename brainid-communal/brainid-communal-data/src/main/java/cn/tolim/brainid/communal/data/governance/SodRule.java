package cn.tolim.brainid.communal.data.governance;

import java.time.Instant;

public record SodRule(String id, String instId, String name, String roleA, String roleB,
                      SodSeverity severity, int status, String createdBy, Instant createdDate) {

    public static final int ENABLED = 1;

    public boolean enabled() {
        return status == ENABLED;
    }
}