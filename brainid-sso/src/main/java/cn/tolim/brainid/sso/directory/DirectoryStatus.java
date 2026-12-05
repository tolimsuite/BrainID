package cn.tolim.brainid.sso.directory;

import java.time.Instant;

public record DirectoryStatus(
        boolean enabled,
        int port,
        String baseDn,
        int userCount,
        int groupCount,
        Instant lastRefresh) {
}