package cn.tolim.brainid.mgpt.scimclient;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class ScimConnectionViews {

    private ScimConnectionViews() {
    }

    public record ScimConnectionView(
            String id,
            String name,
            String endpoint,
            String authMode,
            String token,
            String username,
            String password,
            boolean enabled,
            Instant lastRun,
            String status,
            String createdBy,
            Instant createdDate) {
    }

    public record ScimConnectionRequest(
            @NotBlank @Size(max = 128) String name,
            @NotBlank @Size(max = 1024) String endpoint,
            @NotBlank @Size(max = 16) String authMode,
            @Size(max = 1024) String token,
            @Size(max = 255) String username,
            @Size(max = 1024) String password,
            Boolean enabled) {
    }

    public record ScimConnectionPage(
            int page,
            int size,
            long total,
            List<ScimConnectionView> rows) {
    }

    public record ScimTestResult(
            boolean reachable,
            int statusCode,
            String message) {
    }

    public record ScimRunRow(
            String resource,
            String status,
            int created,
            int updated,
            int skipped,
            int failed,
            String message) {
    }

    public record ScimRunResponse(
            String connectionId,
            List<ScimRunRow> runs) {
    }

    public record ScimLogRow(
            String id,
            String resource,
            String status,
            int created,
            int updated,
            int skipped,
            int failed,
            String message,
            Instant createdDate) {
    }

    public record ScimLogPage(
            int page,
            int size,
            long total,
            List<ScimLogRow> rows) {
    }
}