package cn.tolim.brainid.communal.data.authz.decision;

import java.util.List;

public record DecisionItemResult(
        String code,
        boolean allowed,
        List<DecisionReason> reasons,
        List<GrantSource> sources,
        DataObligation data) {

    public DecisionItemResult {
        if (code == null) {
            throw new IllegalArgumentException("code must not be null");
        }
        if (reasons == null) {
            throw new IllegalArgumentException("reasons must not be null");
        }
        if (sources == null) {
            throw new IllegalArgumentException("sources must not be null");
        }
        reasons = List.copyOf(reasons);
        sources = List.copyOf(sources);
    }
}
