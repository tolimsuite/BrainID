package cn.tolim.brainid.communal.data.authz.decision;

import java.time.OffsetDateTime;
import java.util.List;

public record DecisionResult(
        boolean allowed,
        DecisionMode mode,
        AuthorizationSubject subject,
        AuthorizationApplication application,
        List<DecisionItemResult> results,
        DecisionVersion version,
        OffsetDateTime evaluatedAt) {

    public DecisionResult {
        if (mode == null) {
            throw new IllegalArgumentException("mode must not be null");
        }
        if (subject == null) {
            throw new IllegalArgumentException("subject must not be null");
        }
        if (application == null) {
            throw new IllegalArgumentException("application must not be null");
        }
        if (results == null) {
            throw new IllegalArgumentException("results must not be null");
        }
        if (version == null) {
            throw new IllegalArgumentException("version must not be null");
        }
        if (evaluatedAt == null) {
            throw new IllegalArgumentException("evaluatedAt must not be null");
        }
        results = List.copyOf(results);
    }
}
