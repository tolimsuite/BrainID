package cn.tolim.brainid.openapi.grpc.v1;

import com.google.protobuf.Empty;
import io.grpc.BindableService;
import io.grpc.CallOptions;
import io.grpc.Channel;
import io.grpc.MethodDescriptor;
import io.grpc.ServerServiceDefinition;
import io.grpc.stub.AbstractStub;
import io.grpc.stub.ClientCalls;
import io.grpc.stub.ServerCalls;
import io.grpc.stub.StreamObserver;

public final class OrganizationServiceGrpc {

    private OrganizationServiceGrpc() {
    }

    public static final String SERVICE_NAME = "brainid.idm.v1.OrganizationService";

    private static final MethodDescriptor<ListOrganizationsRequest, ListOrganizationsResponse>
            LIST_ORGANIZATIONS = GrpcUnaryMethods.unary(SERVICE_NAME, "ListOrganizations",
            ListOrganizationsRequest.getDefaultInstance(),
            ListOrganizationsResponse.getDefaultInstance());

    private static final MethodDescriptor<GetOrganizationRequest, OrganizationItem>
            GET_ORGANIZATION = GrpcUnaryMethods.unary(SERVICE_NAME, "GetOrganization",
            GetOrganizationRequest.getDefaultInstance(), OrganizationItem.getDefaultInstance());

    private static final MethodDescriptor<CreateOrganizationRequest, OrganizationItem>
            CREATE_ORGANIZATION = GrpcUnaryMethods.unary(SERVICE_NAME, "CreateOrganization",
            CreateOrganizationRequest.getDefaultInstance(), OrganizationItem.getDefaultInstance());

    private static final MethodDescriptor<UpdateOrganizationRequest, OrganizationItem>
            UPDATE_ORGANIZATION = GrpcUnaryMethods.unary(SERVICE_NAME, "UpdateOrganization",
            UpdateOrganizationRequest.getDefaultInstance(), OrganizationItem.getDefaultInstance());

    private static final MethodDescriptor<DeleteOrganizationRequest, Empty>
            DELETE_ORGANIZATION = GrpcUnaryMethods.unary(SERVICE_NAME, "DeleteOrganization",
            DeleteOrganizationRequest.getDefaultInstance(), Empty.getDefaultInstance());

    public static MethodDescriptor<ListOrganizationsRequest, ListOrganizationsResponse>
            getListOrganizationsMethod() {
        return LIST_ORGANIZATIONS;
    }

    public static MethodDescriptor<GetOrganizationRequest, OrganizationItem>
            getGetOrganizationMethod() {
        return GET_ORGANIZATION;
    }

    public static MethodDescriptor<CreateOrganizationRequest, OrganizationItem>
            getCreateOrganizationMethod() {
        return CREATE_ORGANIZATION;
    }

    public static MethodDescriptor<UpdateOrganizationRequest, OrganizationItem>
            getUpdateOrganizationMethod() {
        return UPDATE_ORGANIZATION;
    }

    public static MethodDescriptor<DeleteOrganizationRequest, Empty>
            getDeleteOrganizationMethod() {
        return DELETE_ORGANIZATION;
    }

    public static OrganizationServiceBlockingStub newBlockingStub(Channel channel) {
        return new OrganizationServiceBlockingStub(channel, CallOptions.DEFAULT);
    }

    public static final class OrganizationServiceBlockingStub
            extends AbstractStub<OrganizationServiceBlockingStub> {

        private OrganizationServiceBlockingStub(Channel channel, CallOptions callOptions) {
            super(channel, callOptions);
        }

        @Override
        protected OrganizationServiceBlockingStub build(Channel channel,
                                                        CallOptions callOptions) {
            return new OrganizationServiceBlockingStub(channel, callOptions);
        }

        public ListOrganizationsResponse listOrganizations(ListOrganizationsRequest request) {
            return ClientCalls.blockingUnaryCall(getChannel(), LIST_ORGANIZATIONS, getCallOptions(), request);
        }

        public OrganizationItem getOrganization(GetOrganizationRequest request) {
            return ClientCalls.blockingUnaryCall(getChannel(), GET_ORGANIZATION, getCallOptions(), request);
        }

        public OrganizationItem createOrganization(CreateOrganizationRequest request) {
            return ClientCalls.blockingUnaryCall(getChannel(), CREATE_ORGANIZATION, getCallOptions(), request);
        }

        public OrganizationItem updateOrganization(UpdateOrganizationRequest request) {
            return ClientCalls.blockingUnaryCall(getChannel(), UPDATE_ORGANIZATION, getCallOptions(), request);
        }

        public Empty deleteOrganization(DeleteOrganizationRequest request) {
            return ClientCalls.blockingUnaryCall(getChannel(), DELETE_ORGANIZATION, getCallOptions(), request);
        }
    }

    public abstract static class OrganizationServiceImplBase implements BindableService {

        public void listOrganizations(ListOrganizationsRequest request,
                                      StreamObserver<ListOrganizationsResponse> observer) {
            ServerCalls.asyncUnimplementedUnaryCall(LIST_ORGANIZATIONS, observer);
        }

        public void getOrganization(GetOrganizationRequest request,
                                    StreamObserver<OrganizationItem> observer) {
            ServerCalls.asyncUnimplementedUnaryCall(GET_ORGANIZATION, observer);
        }

        public void createOrganization(CreateOrganizationRequest request,
                                       StreamObserver<OrganizationItem> observer) {
            ServerCalls.asyncUnimplementedUnaryCall(CREATE_ORGANIZATION, observer);
        }

        public void updateOrganization(UpdateOrganizationRequest request,
                                       StreamObserver<OrganizationItem> observer) {
            ServerCalls.asyncUnimplementedUnaryCall(UPDATE_ORGANIZATION, observer);
        }

        public void deleteOrganization(DeleteOrganizationRequest request,
                                       StreamObserver<Empty> observer) {
            ServerCalls.asyncUnimplementedUnaryCall(DELETE_ORGANIZATION, observer);
        }

        @Override
        public final ServerServiceDefinition bindService() {
            return ServerServiceDefinition.builder(SERVICE_NAME)
                    .addMethod(LIST_ORGANIZATIONS,
                            ServerCalls.asyncUnaryCall(new MethodHandlers(this, 0)))
                    .addMethod(GET_ORGANIZATION,
                            ServerCalls.asyncUnaryCall(new MethodHandlers(this, 1)))
                    .addMethod(CREATE_ORGANIZATION,
                            ServerCalls.asyncUnaryCall(new MethodHandlers(this, 2)))
                    .addMethod(UPDATE_ORGANIZATION,
                            ServerCalls.asyncUnaryCall(new MethodHandlers(this, 3)))
                    .addMethod(DELETE_ORGANIZATION,
                            ServerCalls.asyncUnaryCall(new MethodHandlers(this, 4)))
                    .build();
        }
    }

    private static final class MethodHandlers<ReqT, RespT>
            implements ServerCalls.UnaryMethod<ReqT, RespT> {

        private final OrganizationServiceImplBase service;
        private final int methodId;

        private MethodHandlers(OrganizationServiceImplBase service, int methodId) {
            this.service = service;
            this.methodId = methodId;
        }

        @SuppressWarnings("unchecked")
        @Override
        public void invoke(ReqT request, StreamObserver<RespT> responseObserver) {
            switch (methodId) {
                case 0 -> service.listOrganizations((ListOrganizationsRequest) request,
                        (StreamObserver<ListOrganizationsResponse>) responseObserver);
                case 1 -> service.getOrganization((GetOrganizationRequest) request,
                        (StreamObserver<OrganizationItem>) responseObserver);
                case 2 -> service.createOrganization((CreateOrganizationRequest) request,
                        (StreamObserver<OrganizationItem>) responseObserver);
                case 3 -> service.updateOrganization((UpdateOrganizationRequest) request,
                        (StreamObserver<OrganizationItem>) responseObserver);
                case 4 -> service.deleteOrganization((DeleteOrganizationRequest) request,
                        (StreamObserver<Empty>) responseObserver);
                default -> throw new AssertionError("Unknown method id " + methodId);
            }
        }
    }
}