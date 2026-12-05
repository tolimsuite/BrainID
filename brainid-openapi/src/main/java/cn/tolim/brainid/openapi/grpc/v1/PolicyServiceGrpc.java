package cn.tolim.brainid.openapi.grpc.v1;

import io.grpc.BindableService;
import io.grpc.CallOptions;
import io.grpc.Channel;
import io.grpc.MethodDescriptor;
import io.grpc.ServerServiceDefinition;
import io.grpc.stub.AbstractStub;
import io.grpc.stub.ClientCalls;
import io.grpc.stub.ServerCalls;
import io.grpc.stub.StreamObserver;

public final class PolicyServiceGrpc {

    private PolicyServiceGrpc() {
    }

    public static final String SERVICE_NAME = "brainid.idm.v1.PolicyService";

    private static final MethodDescriptor<ListPoliciesRequest, ListPoliciesResponse>
            LIST_POLICIES = GrpcUnaryMethods.unary(SERVICE_NAME, "ListPolicies",
            ListPoliciesRequest.getDefaultInstance(), ListPoliciesResponse.getDefaultInstance());

    private static final MethodDescriptor<EnforcePolicyRequest, EnforcePolicyResponse>
            ENFORCE_POLICY = GrpcUnaryMethods.unary(SERVICE_NAME, "EnforcePolicy",
            EnforcePolicyRequest.getDefaultInstance(),
            EnforcePolicyResponse.getDefaultInstance());

    public static MethodDescriptor<ListPoliciesRequest, ListPoliciesResponse>
            getListPoliciesMethod() {
        return LIST_POLICIES;
    }

    public static MethodDescriptor<EnforcePolicyRequest, EnforcePolicyResponse>
            getEnforcePolicyMethod() {
        return ENFORCE_POLICY;
    }

    public static PolicyServiceBlockingStub newBlockingStub(Channel channel) {
        return new PolicyServiceBlockingStub(channel, CallOptions.DEFAULT);
    }

    public static final class PolicyServiceBlockingStub
            extends AbstractStub<PolicyServiceBlockingStub> {

        private PolicyServiceBlockingStub(Channel channel, CallOptions callOptions) {
            super(channel, callOptions);
        }

        @Override
        protected PolicyServiceBlockingStub build(Channel channel, CallOptions callOptions) {
            return new PolicyServiceBlockingStub(channel, callOptions);
        }

        public ListPoliciesResponse listPolicies(ListPoliciesRequest request) {
            return ClientCalls.blockingUnaryCall(getChannel(), LIST_POLICIES, getCallOptions(), request);
        }

        public EnforcePolicyResponse enforcePolicy(EnforcePolicyRequest request) {
            return ClientCalls.blockingUnaryCall(getChannel(), ENFORCE_POLICY, getCallOptions(), request);
        }
    }

    public abstract static class PolicyServiceImplBase implements BindableService {

        public void listPolicies(ListPoliciesRequest request,
                                 StreamObserver<ListPoliciesResponse> observer) {
            ServerCalls.asyncUnimplementedUnaryCall(LIST_POLICIES, observer);
        }

        public void enforcePolicy(EnforcePolicyRequest request,
                                  StreamObserver<EnforcePolicyResponse> observer) {
            ServerCalls.asyncUnimplementedUnaryCall(ENFORCE_POLICY, observer);
        }

        @Override
        public final ServerServiceDefinition bindService() {
            return ServerServiceDefinition.builder(SERVICE_NAME)
                    .addMethod(LIST_POLICIES,
                            ServerCalls.asyncUnaryCall(new MethodHandlers(this, 0)))
                    .addMethod(ENFORCE_POLICY,
                            ServerCalls.asyncUnaryCall(new MethodHandlers(this, 1)))
                    .build();
        }
    }

    private static final class MethodHandlers<ReqT, RespT>
            implements ServerCalls.UnaryMethod<ReqT, RespT> {

        private final PolicyServiceImplBase service;
        private final int methodId;

        private MethodHandlers(PolicyServiceImplBase service, int methodId) {
            this.service = service;
            this.methodId = methodId;
        }

        @SuppressWarnings("unchecked")
        @Override
        public void invoke(ReqT request, StreamObserver<RespT> responseObserver) {
            switch (methodId) {
                case 0 -> service.listPolicies((ListPoliciesRequest) request,
                        (StreamObserver<ListPoliciesResponse>) responseObserver);
                case 1 -> service.enforcePolicy((EnforcePolicyRequest) request,
                        (StreamObserver<EnforcePolicyResponse>) responseObserver);
                default -> throw new AssertionError("Unknown method id " + methodId);
            }
        }
    }
}