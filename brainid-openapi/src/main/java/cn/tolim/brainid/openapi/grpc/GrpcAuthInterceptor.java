package cn.tolim.brainid.openapi.grpc;

import cn.tolim.brainid.communal.core.error.DomainException;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.risk.QuotaService;
import cn.tolim.brainid.openapi.security.ApplicationCredentialAuthenticator;
import cn.tolim.brainid.openapi.security.OpenApiPrincipal;
import io.grpc.Context;
import io.grpc.Contexts;
import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;
import io.grpc.Status;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class GrpcAuthInterceptor implements ServerInterceptor {

    private static final Logger LOGGER = LoggerFactory.getLogger(GrpcAuthInterceptor.class);
    private static final Metadata.Key<String> AUTHORIZATION =
            Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER);
    private static final String OPENAPI_REQUEST_QUOTA = "openapi.requests";
    private static final String QUOTA_EXCEEDED_CODE = "QUOTA_EXCEEDED";

    private final ApplicationCredentialAuthenticator authenticator;
    private final QuotaService quotaService;

    public GrpcAuthInterceptor(ApplicationCredentialAuthenticator authenticator,
                               QuotaService quotaService) {
        this.authenticator = authenticator;
        this.quotaService = quotaService;
    }

    @Override
    public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(ServerCall<ReqT, RespT> call,
                                                                 Metadata headers,
                                                                 ServerCallHandler<ReqT, RespT> next) {
        String method = call.getMethodDescriptor().getFullMethodName();
        Optional<Apps> authenticated = authenticator.authenticate(headers.get(AUTHORIZATION));
        if (authenticated.isEmpty()) {
            LOGGER.info("Rejected gRPC call {}: invalid application credential", method);
            call.close(Status.UNAUTHENTICATED, new Metadata());
            return new ServerCall.Listener<>() {
            };
        }
        Apps application = authenticated.get();
        Status quotaStatus = checkQuota(method, application.getInstId());
        if (!quotaStatus.isOk()) {
            call.close(quotaStatus, new Metadata());
            return new ServerCall.Listener<>() {
            };
        }
        Context context = GrpcCallContext.attach(Context.current(),
                new OpenApiPrincipal(application.getId(), application.getInstId()));
        return Contexts.interceptCall(context, call, headers, next);
    }

    private Status checkQuota(String method, String instId) {
        try {
            quotaService.check(instId, OPENAPI_REQUEST_QUOTA, 1);
            return Status.OK;
        } catch (RuntimeException exception) {
            if (exception instanceof DomainException domain
                    && QUOTA_EXCEEDED_CODE.equals(domain.getCode())) {
                LOGGER.info("Rejected gRPC call {}: {} exceeded for instId={}", method,
                        OPENAPI_REQUEST_QUOTA, instId);
                return Status.RESOURCE_EXHAUSTED;
            }
            LOGGER.error("Open API gRPC quota check failed, method={}, instId={}",
                    method, instId, exception);
            return Status.UNAVAILABLE;
        }
    }
}