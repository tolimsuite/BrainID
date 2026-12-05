package cn.tolim.brainid.communal.identity.scim;

import jakarta.servlet.http.HttpServletRequest;

public final class OpenApiTenant {

    public static final String INST_ID_ATTRIBUTE = "brainid.openapi.instId";

    private OpenApiTenant() {
    }

    public static String require(HttpServletRequest request) {
        Object value = request.getAttribute(INST_ID_ATTRIBUTE);
        if (value instanceof String instId && !instId.isBlank()) {
            return instId;
        }
        throw new IllegalStateException("Open API tenant is not established");
    }
}
