package cn.tolim.brainid.communal.data.idm.privacy;

import java.time.Instant;

public record LoginSessionSummary(
        Instant loginTime,
        Instant logoutTime,
        String sourceIp,
        String browser,
        String platform,
        String provider,
        int sessionStatus) {
}