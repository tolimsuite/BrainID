package cn.tolim.brainid.oauth.authorization;

import cn.tolim.brainid.communal.data.authz.decision.DataDefault;
import cn.tolim.brainid.communal.data.authz.decision.DatasetGrant;

public record AuthorizationDatasetView(
        String dataset,
        DataDefault defaultScope,
        int policyCount) {

    public static AuthorizationDatasetView from(DatasetGrant dataset) {
        return new AuthorizationDatasetView(
                dataset.dataset(),
                dataset.defaultScope(),
                dataset.policyCount());
    }
}
