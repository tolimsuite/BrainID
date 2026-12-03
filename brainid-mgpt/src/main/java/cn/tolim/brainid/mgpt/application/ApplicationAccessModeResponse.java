package cn.tolim.brainid.mgpt.application;

import cn.tolim.brainid.communal.data.authz.decision.AccessMode;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationApplication;

public record ApplicationAccessModeResponse(
        String appId,
        AccessMode accessMode) {

    public static ApplicationAccessModeResponse from(AuthorizationApplication application) {
        return new ApplicationAccessModeResponse(
                application.appId(),
                application.accessMode());
    }
}
