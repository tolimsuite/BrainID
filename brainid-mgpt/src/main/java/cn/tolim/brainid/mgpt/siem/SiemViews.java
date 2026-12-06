package cn.tolim.brainid.mgpt.siem;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class SiemViews {

    private SiemViews() {
    }

    public record Target(
            String id,
            String name,
            String host,
            int port,
            String protocol,
            String format,
            int facility,
            boolean tls,
            int status,
            String createdBy,
            Instant createdDate) {
    }

    public record TargetRequest(
            @NotBlank @Size(max = 128) String name,
            @NotBlank @Size(max = 255) String host,
            @Min(1) @Max(65535) int port,
            @NotBlank @Size(max = 8) String protocol,
            @NotBlank @Size(max = 16) String format,
            @Min(0) @Max(23) Integer facility,
            Boolean tls,
            @Min(0) @Max(1) Integer status) {
    }

    public record TestRequest(
            @NotBlank @Size(max = 45) String targetId) {
    }

    public record TestResult(
            boolean delivered,
            String error) {
    }
}