package cn.tolim.brainid.mgpt.radius;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class RadiusClientViews {

    private RadiusClientViews() {
    }

    public record ClientView(
            String id,
            String instId,
            String name,
            String cidr,
            int status,
            Instant createdDate) {
    }

    public record ClientPage(
            int page,
            int size,
            long total,
            List<ClientView> rows) {
    }

    public record ClientRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Size(max = 64) String cidr,
            @Size(max = 255) String secret,
            @Min(1) @Max(2) Integer status) {
    }
}