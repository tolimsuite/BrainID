package cn.tolim.brainid.oauth.authorization;

import cn.tolim.brainid.communal.data.authz.decision.AccessMode;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationApplication;

public record AuthorizationApplicationView(
        String appId,
        String appName,
        AccessMode accessMode) {

    public static AuthorizationApplicationView from(AuthorizationApplication application) {
        return new AuthorizationApplicationView(
                application.appId(),
                application.appName(),
                application.accessMode());
    }
}
