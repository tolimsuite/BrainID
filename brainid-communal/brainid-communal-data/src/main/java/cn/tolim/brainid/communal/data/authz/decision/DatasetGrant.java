package cn.tolim.brainid.communal.data.authz.decision;

public record DatasetGrant(
        String dataset,
        DataDefault defaultScope,
        int policyCount) {

    public DatasetGrant {
        if (dataset == null) {
            throw new IllegalArgumentException("dataset must not be null");
        }
        if (defaultScope == null) {
            throw new IllegalArgumentException("defaultScope must not be null");
        }
    }
}
