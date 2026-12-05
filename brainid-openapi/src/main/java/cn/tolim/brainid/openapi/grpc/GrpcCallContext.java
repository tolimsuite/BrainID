package cn.tolim.brainid.openapi.grpc;

import cn.tolim.brainid.openapi.security.OpenApiPrincipal;
import io.grpc.Context;

public final class GrpcCallContext {

    private static final Context.Key<OpenApiPrincipal> PRINCIPAL =
            Context.key("brainid.openapi.grpc.principal");

    private GrpcCallContext() {
    }

    static Context attach(Context parent, OpenApiPrincipal principal) {
        return parent.withValue(PRINCIPAL, principal);
    }

    public static OpenApiPrincipal requirePrincipal() {
        OpenApiPrincipal principal = PRINCIPAL.get();
        if (principal == null) {
            throw new GrpcUnauthenticatedException();
        }
        return principal;
    }
}