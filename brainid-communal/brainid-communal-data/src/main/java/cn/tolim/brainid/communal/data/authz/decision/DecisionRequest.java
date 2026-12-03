package cn.tolim.brainid.communal.data.authz.decision;

import java.util.List;

public record DecisionRequest(
        List<DecisionItem> requests,
        DecisionMode mode,
        boolean includeProvenance) {

    public DecisionRequest {
        if (requests == null) {
            throw new IllegalArgumentException("requests must not be null");
        }
        if (mode == null) {
            throw new IllegalArgumentException("mode must not be null");
        }
        requests = List.copyOf(requests);
    }
}
