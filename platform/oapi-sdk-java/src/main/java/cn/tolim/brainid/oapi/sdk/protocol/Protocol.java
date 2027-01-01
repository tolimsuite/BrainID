package cn.tolim.brainid.oapi.sdk.protocol;

import cn.tolim.brainid.oapi.sdk.config.ProtocolType;
import cn.tolim.brainid.oapi.sdk.model.AuthResult;
import cn.tolim.brainid.oapi.sdk.model.LoginStartResult;
import java.util.Map;

/** Application protocol login/callback handler. */
public interface Protocol {
    ProtocolType type();

    LoginStartResult startLogin(ProtocolContext context, String redirectAfter);

    default AuthResult handleCallback(ProtocolContext context, Map<String, String> params) {
        return handleCallback(context, params, null);
    }

    /**
     * Handles a protocol callback with the raw value of the browser-bound login state cookie
     * (may be {@code null} for protocols/callbacks that opted into unsolicited responses).
     */
    AuthResult handleCallback(ProtocolContext context, Map<String, String> params,
                              String loginStateCookie);
}
