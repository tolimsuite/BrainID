package cn.tolim.brainid.communal.protocol.oauth20.common.exceptions;

import cn.tolim.brainid.communal.protocol.oauth20.common.util.OAuth2Utils;

import java.util.Set;

@SuppressWarnings("serial")
public class InsufficientScopeException extends OAuth2Exception {

    public InsufficientScopeException(String msg, Set<String> validScope) {
        this(msg);
        addAdditionalInformation("scope", OAuth2Utils.formatParameterList(validScope));
    }

    public InsufficientScopeException(String msg) {
        super(msg);
    }

    @Override
    public int getHttpErrorCode() {
        return 403;
    }

    @Override
    public String getOAuth2ErrorCode() {
        return "insufficient_scope";
    }

}
