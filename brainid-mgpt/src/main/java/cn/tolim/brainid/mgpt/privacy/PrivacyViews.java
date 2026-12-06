package cn.tolim.brainid.mgpt.privacy;

import java.time.Instant;

public final class PrivacyViews {

    private PrivacyViews() {
    }

    public record GdprRequestView(
            String id,
            String userId,
            String username,
            String type,
            String status,
            Instant requestedDate,
            Instant completedDate) {
    }

    public record GdprRequestDetail(
            String id,
            String userId,
            String username,
            String type,
            String status,
            Instant requestedDate,
            Instant completedDate,
            String detail) {
    }

    public record GdprRequestQuery(
            String userId,
            String type,
            String status,
            Integer page,
            Integer size) {
    }
}