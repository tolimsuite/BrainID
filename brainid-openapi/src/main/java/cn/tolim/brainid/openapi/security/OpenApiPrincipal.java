package cn.tolim.brainid.openapi.security;

import jakarta.servlet.http.HttpServletRequest;

public record OpenApiPrincipal(String appId, String instId) {

    public static final String ATTRIBUTE = "brainid.openapi.principal";

    public static OpenApiPrincipal require(HttpServletRequest request) {
        Object value = request.getAttribute(ATTRIBUTE);
        if (value instanceof OpenApiPrincipal principal) {
            return principal;
        }
        throw new IllegalStateException("Open API principal is not established");
    }
}
