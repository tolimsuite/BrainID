package cn.tolim.brainid.oapi.sdk.protocol;

import cn.tolim.brainid.oapi.sdk.config.ProtocolType;
import cn.tolim.brainid.oapi.sdk.model.AuthResult;
import cn.tolim.brainid.oapi.sdk.model.LoginStartResult;
import java.util.Map;

/** Application protocol login/callback handler. */
public interface Protocol {
    ProtocolType type();

    LoginStartResult startLogin(ProtocolContext context, String redirectAfter);

    AuthResult handleCallback(ProtocolContext context, Map<String, String> params);
}
