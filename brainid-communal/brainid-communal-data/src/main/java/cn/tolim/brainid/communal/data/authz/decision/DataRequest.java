package cn.tolim.brainid.communal.data.authz.decision;

import java.util.List;

public record DataRequest(
        String dataset,
        String action,
        List<ResourceAttribute> attributes) {

    public DataRequest {
        if (dataset == null) {
            throw new IllegalArgumentException("dataset must not be null");
        }
        if (action == null) {
            throw new IllegalArgumentException("action must not be null");
        }
        if (attributes == null) {
            throw new IllegalArgumentException("attributes must not be null");
        }
        attributes = List.copyOf(attributes);
    }
}
