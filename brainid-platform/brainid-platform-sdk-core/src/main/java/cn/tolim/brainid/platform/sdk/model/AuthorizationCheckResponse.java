package cn.tolim.brainid.platform.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.OffsetDateTime;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AuthorizationCheckResponse(
        boolean allowed,
        DecisionMode mode,
        AuthorizationSubject subject,
        AuthorizationApplication application,
        List<AuthorizationResult> results,
        AuthorizationVersion version,
        OffsetDateTime evaluatedAt) {

    public AuthorizationCheckResponse {
        if (mode == null) {
            throw new IllegalArgumentException("mode is required");
        }
        if (subject == null) {
            throw new IllegalArgumentException("subject is required");
        }
        if (application == null) {
            throw new IllegalArgumentException("application is required");
        }
        if (results == null) {
            throw new IllegalArgumentException("results are required");
        }
        if (version == null) {
            throw new IllegalArgumentException("version is required");
        }
        if (evaluatedAt == null) {
            throw new IllegalArgumentException("evaluatedAt is required");
        }
        results = List.copyOf(results);
    }
}
