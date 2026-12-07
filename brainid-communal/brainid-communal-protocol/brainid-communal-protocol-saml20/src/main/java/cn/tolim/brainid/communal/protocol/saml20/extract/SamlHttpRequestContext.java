package cn.tolim.brainid.communal.protocol.saml20.extract;

import jakarta.servlet.http.HttpServletRequest;
import org.opensaml.messaging.context.BaseContext;

public final class SamlHttpRequestContext extends BaseContext {

    private final HttpServletRequest request;

    public SamlHttpRequestContext(HttpServletRequest request) {
        this.request = request;
    }

    public HttpServletRequest getRequest() {
        return request;
    }
}