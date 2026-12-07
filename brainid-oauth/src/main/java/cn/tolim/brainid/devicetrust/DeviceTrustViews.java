package cn.tolim.brainid.devicetrust;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class DeviceTrustViews {

    private DeviceTrustViews() {
    }

    public record RegisterRequest(
            @Size(max = 100) String name,
            @Size(max = 64) String platform,
            String deviceId) {
    }

    public record ReportRequest(
            @NotBlank String deviceId,
            @NotNull Boolean encrypted,
            @NotNull Boolean firewall,
            @Size(max = 64) String osVersion,
            @Size(max = 2000) String detail) {
    }

    public record Device(
            String id,
            String deviceId,
            String name,
            String platform,
            String trustState,
            Instant lastSeen,
            Instant createdDate,
            Instant revokedDate) {
    }

    public record DevicePage(
            int page,
            int size,
            long total,
            List<Device> rows) {
    }

    public record RevokedDevices(int revoked) {
    }
}