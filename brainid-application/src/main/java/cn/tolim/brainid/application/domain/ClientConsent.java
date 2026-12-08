package cn.tolim.brainid.application.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

public record ClientConsent(
        long id,
        long clientId,
        String subjectId,
        List<String> scopes,
        Instant grantedAt,
        int version) {

    public ClientConsent {
        Objects.requireNonNull(subjectId, "subjectId must not be null");
        Objects.requireNonNull(scopes, "scopes must not be null");
        Objects.requireNonNull(grantedAt, "grantedAt must not be null");
        scopes = List.copyOf(scopes);
    }
}