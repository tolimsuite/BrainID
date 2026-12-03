package cn.tolim.brainid.communal.data.authz.decision;

public record DecisionItem(String code, DataRequest data) {

    public DecisionItem {
        if (code == null) {
            throw new IllegalArgumentException("code must not be null");
        }
    }
}
