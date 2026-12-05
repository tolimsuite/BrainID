package cn.tolim.brainid.openapi.grpc;

import cn.tolim.brainid.openapi.grpc.v1.EnforcePolicyRequest;
import cn.tolim.brainid.openapi.grpc.v1.EnforcePolicyResponse;
import cn.tolim.brainid.openapi.identity.OpenApiPolicyService;
import cn.tolim.brainid.openapi.identity.PolicyEnforceRequest;
import cn.tolim.brainid.openapi.identity.PolicyEnforceResult;
import cn.tolim.brainid.openapi.security.OpenApiPrincipal;
import io.grpc.Context;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PolicyGrpcServiceTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
    private final OpenApiPolicyService policyService = mock(OpenApiPolicyService.class);
    private final PolicyGrpcService grpcService = new PolicyGrpcService(policyService, validator);
    private final RecordingObserver<EnforcePolicyResponse> observer = new RecordingObserver<>();

    @Test
    void enforcesPoliciesWithTheAuthenticatedTenant() {
        when(policyService.enforce(eq("inst-1"), eq(new PolicyEnforceRequest("alice", "docs",
                "report", "read", Map.of("region", "eu")))))
                .thenReturn(new PolicyEnforceResult(true));

        runAsPrincipal(() -> grpcService.enforcePolicy(EnforcePolicyRequest.newBuilder()
                .setSub("alice")
                .setDom("docs")
                .setObj("report")
                .setAct("read")
                .putContext("region", "eu")
                .build(), observer));

        assertThat(observer.value().getAllowed()).isTrue();
    }

    @Test
    void rejectsEnforceRequestsWithoutAnAction() {
        runAsPrincipal(() -> grpcService.enforcePolicy(EnforcePolicyRequest.newBuilder()
                .setSub("alice")
                .setDom("docs")
                .setObj("report")
                .build(), observer));

        assertThat(observer.failure()).isInstanceOfSatisfying(StatusRuntimeException.class,
                failure -> {
                    assertThat(failure.getStatus().getCode())
                            .isEqualTo(Status.Code.INVALID_ARGUMENT);
                    assertThat(failure.getStatus().getDescription()).contains("act");
                });
        verifyNoInteractions(policyService);
    }

    private static void runAsPrincipal(Runnable call) {
        GrpcCallContext.attach(Context.current(), new OpenApiPrincipal("order", "inst-1"))
                .run(call);
    }

    private static final class RecordingObserver<T> implements StreamObserver<T> {

        private T value;
        private Throwable failure;

        @Override
        public void onNext(T next) {
            this.value = next;
        }

        @Override
        public void onError(Throwable error) {
            this.failure = error;
        }

        @Override
        public void onCompleted() {
        }

        T value() {
            return value;
        }

        Throwable failure() {
            return failure;
        }
    }
}