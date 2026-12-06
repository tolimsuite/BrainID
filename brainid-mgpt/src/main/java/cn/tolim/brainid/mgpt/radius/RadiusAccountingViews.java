package cn.tolim.brainid.mgpt.radius;

import java.time.Instant;
import java.util.List;

public final class RadiusAccountingViews {

    private RadiusAccountingViews() {
    }

    public record AccountingView(
            String id,
            String sessionId,
            String username,
            String nasIp,
            int nasPort,
            String status,
            long inputOctets,
            long outputOctets,
            long sessionTime,
            Instant eventTime,
            Instant createdDate) {
    }

    public record AccountingPage(
            int page,
            int size,
            long total,
            List<AccountingView> rows) {
    }
}