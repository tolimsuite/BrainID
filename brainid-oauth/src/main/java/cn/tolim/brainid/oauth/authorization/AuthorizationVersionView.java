package cn.tolim.brainid.oauth.authorization;

import cn.tolim.brainid.communal.data.authz.decision.DecisionVersion;

public record AuthorizationVersionView(long tenant, long app) {

    public static AuthorizationVersionView from(DecisionVersion version) {
        return new AuthorizationVersionView(version.tenant(), version.app());
    }
}
