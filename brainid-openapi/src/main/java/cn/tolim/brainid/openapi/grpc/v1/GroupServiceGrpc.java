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

public final class GroupServiceGrpc {

    private GroupServiceGrpc() {
    }

    public static final String SERVICE_NAME = "brainid.idm.v1.GroupService";

    private static final MethodDescriptor<ListGroupsRequest, ListGroupsResponse> LIST_GROUPS =
            GrpcUnaryMethods.unary(SERVICE_NAME, "ListGroups",
                    ListGroupsRequest.getDefaultInstance(), ListGroupsResponse.getDefaultInstance());

    private static final MethodDescriptor<GetGroupRequest, GroupItem> GET_GROUP =
            GrpcUnaryMethods.unary(SERVICE_NAME, "GetGroup",
                    GetGroupRequest.getDefaultInstance(), GroupItem.getDefaultInstance());

    public static MethodDescriptor<ListGroupsRequest, ListGroupsResponse> getListGroupsMethod() {
        return LIST_GROUPS;
    }

    public static MethodDescriptor<GetGroupRequest, GroupItem> getGetGroupMethod() {
        return GET_GROUP;
    }

    public static GroupServiceBlockingStub newBlockingStub(Channel channel) {
        return new GroupServiceBlockingStub(channel, CallOptions.DEFAULT);
    }

    public static final class GroupServiceBlockingStub
            extends AbstractStub<GroupServiceBlockingStub> {

        private GroupServiceBlockingStub(Channel channel, CallOptions callOptions) {
            super(channel, callOptions);
        }

        @Override
        protected GroupServiceBlockingStub build(Channel channel, CallOptions callOptions) {
            return new GroupServiceBlockingStub(channel, callOptions);
        }

        public ListGroupsResponse listGroups(ListGroupsRequest request) {
            return ClientCalls.blockingUnaryCall(getChannel(), LIST_GROUPS, getCallOptions(), request);
        }

        public GroupItem getGroup(GetGroupRequest request) {
            return ClientCalls.blockingUnaryCall(getChannel(), GET_GROUP, getCallOptions(), request);
        }
    }

    public abstract static class GroupServiceImplBase implements BindableService {

        public void listGroups(ListGroupsRequest request,
                               StreamObserver<ListGroupsResponse> observer) {
            ServerCalls.asyncUnimplementedUnaryCall(LIST_GROUPS, observer);
        }

        public void getGroup(GetGroupRequest request, StreamObserver<GroupItem> observer) {
            ServerCalls.asyncUnimplementedUnaryCall(GET_GROUP, observer);
        }

        @Override
        public final ServerServiceDefinition bindService() {
            return ServerServiceDefinition.builder(SERVICE_NAME)
                    .addMethod(LIST_GROUPS, ServerCalls.asyncUnaryCall(new MethodHandlers(this, 0)))
                    .addMethod(GET_GROUP, ServerCalls.asyncUnaryCall(new MethodHandlers(this, 1)))
                    .build();
        }
    }

    private static final class MethodHandlers<ReqT, RespT>
            implements ServerCalls.UnaryMethod<ReqT, RespT> {

        private final GroupServiceImplBase service;
        private final int methodId;

        private MethodHandlers(GroupServiceImplBase service, int methodId) {
            this.service = service;
            this.methodId = methodId;
        }

        @SuppressWarnings("unchecked")
        @Override
        public void invoke(ReqT request, StreamObserver<RespT> responseObserver) {
            switch (methodId) {
                case 0 -> service.listGroups((ListGroupsRequest) request,
                        (StreamObserver<ListGroupsResponse>) responseObserver);
                case 1 -> service.getGroup((GetGroupRequest) request,
                        (StreamObserver<GroupItem>) responseObserver);
                default -> throw new AssertionError("Unknown method id " + methodId);
            }
        }
    }
}