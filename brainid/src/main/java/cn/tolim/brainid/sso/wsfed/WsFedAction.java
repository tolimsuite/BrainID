package cn.tolim.brainid.sso.wsfed;

import cn.tolim.brainid.communal.core.error.ValidationException;

public enum WsFedAction {

    SIGN_IN("wsignin1.0"),

    SIGN_OUT("wsignout1.0");

    private final String parameter;

    WsFedAction(String parameter) {
        this.parameter = parameter;
    }

    public String parameter() {
        return parameter;
    }

    public static WsFedAction parse(String wa) {
        if (wa != null) {
            for (WsFedAction action : values()) {
                if (action.parameter.equals(wa)) {
                    return action;
                }
            }
        }
        throw new ValidationException("WSFED_ACTION_INVALID",
                "wa must be wsignin1.0 or wsignout1.0");
    }
}