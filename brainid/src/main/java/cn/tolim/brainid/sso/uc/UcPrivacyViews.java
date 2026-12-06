package cn.tolim.brainid.sso.uc;

import jakarta.validation.constraints.NotBlank;

import java.time.Instant;
import java.util.List;

public final class UcPrivacyViews {

    private UcPrivacyViews() {
    }

    public record CreateRequest(
            @NotBlank String type,
            Boolean confirm) {
    }

    public record RequestView(
            String id,
            String type,
            String status,
            Instant requestedDate,
            Instant completedDate) {
    }

    public record RequestPage(
            int page,
            int size,
            long total,
            List<RequestView> rows) {
    }
}