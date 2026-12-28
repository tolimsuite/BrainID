package cn.tolim.brainid.oapi.sdk.model;

import cn.tolim.brainid.oapi.sdk.auth.Auth;

/** Result of {@link Auth#startLogin(String)}: authorization URL and state. */
public final class LoginStartResult {
    private final String url;
    private final String state;

    public LoginStartResult(String url, String state) {
        this.url = url;
        this.state = state;
    }

    public String getUrl() {
        return url;
    }

    public String getState() {
        return state;
    }
}
