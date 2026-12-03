package cn.tolim.brainid.platform.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AuthorizationResult(
        String code,
        boolean allowed,
        List<DecisionReason> reasons,
        List<AuthorizationGrantSource> sources,
        AuthorizationDataObligation data) {

    public AuthorizationResult {
        if (code == null) {
            throw new IllegalArgumentException("code is required");
        }
        if (reasons == null) {
            throw new IllegalArgumentException("reasons are required");
        }
        if (sources == null) {
            throw new IllegalArgumentException("sources are required");
        }
        reasons = List.copyOf(reasons);
        sources = List.copyOf(sources);
    }
}
