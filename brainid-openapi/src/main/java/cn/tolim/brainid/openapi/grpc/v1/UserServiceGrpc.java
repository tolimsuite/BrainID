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

public final class UserServiceGrpc {

    private UserServiceGrpc() {
    }

    public static final String SERVICE_NAME = "brainid.idm.v1.UserService";

    private static final MethodDescriptor<ListUsersRequest, ListUsersResponse> LIST_USERS =
            GrpcUnaryMethods.unary(SERVICE_NAME, "ListUsers",
                    ListUsersRequest.getDefaultInstance(), ListUsersResponse.getDefaultInstance());

    private static final MethodDescriptor<GetUserRequest, UserItem> GET_USER =
            GrpcUnaryMethods.unary(SERVICE_NAME, "GetUser",
                    GetUserRequest.getDefaultInstance(), UserItem.getDefaultInstance());

    private static final MethodDescriptor<CreateUserRequest, UserItem> CREATE_USER =
            GrpcUnaryMethods.unary(SERVICE_NAME, "CreateUser",
                    CreateUserRequest.getDefaultInstance(), UserItem.getDefaultInstance());

    private static final MethodDescriptor<UpdateUserRequest, UserItem> UPDATE_USER =
            GrpcUnaryMethods.unary(SERVICE_NAME, "UpdateUser",
                    UpdateUserRequest.getDefaultInstance(), UserItem.getDefaultInstance());

    private static final MethodDescriptor<DeleteUserRequest, Empty> DELETE_USER =
            GrpcUnaryMethods.unary(SERVICE_NAME, "DeleteUser",
                    DeleteUserRequest.getDefaultInstance(), Empty.getDefaultInstance());

    public static MethodDescriptor<ListUsersRequest, ListUsersResponse> getListUsersMethod() {
        return LIST_USERS;
    }

    public static MethodDescriptor<GetUserRequest, UserItem> getGetUserMethod() {
        return GET_USER;
    }

    public static MethodDescriptor<CreateUserRequest, UserItem> getCreateUserMethod() {
        return CREATE_USER;
    }

    public static MethodDescriptor<UpdateUserRequest, UserItem> getUpdateUserMethod() {
        return UPDATE_USER;
    }

    public static MethodDescriptor<DeleteUserRequest, Empty> getDeleteUserMethod() {
        return DELETE_USER;
    }

    public static UserServiceBlockingStub newBlockingStub(Channel channel) {
        return new UserServiceBlockingStub(channel, CallOptions.DEFAULT);
    }

    public static final class UserServiceBlockingStub
            extends AbstractStub<UserServiceBlockingStub> {

        private UserServiceBlockingStub(Channel channel, CallOptions callOptions) {
            super(channel, callOptions);
        }

        @Override
        protected UserServiceBlockingStub build(Channel channel, CallOptions callOptions) {
            return new UserServiceBlockingStub(channel, callOptions);
        }

        public ListUsersResponse listUsers(ListUsersRequest request) {
            return ClientCalls.blockingUnaryCall(getChannel(), LIST_USERS, getCallOptions(), request);
        }

        public UserItem getUser(GetUserRequest request) {
            return ClientCalls.blockingUnaryCall(getChannel(), GET_USER, getCallOptions(), request);
        }

        public UserItem createUser(CreateUserRequest request) {
            return ClientCalls.blockingUnaryCall(getChannel(), CREATE_USER, getCallOptions(), request);
        }

        public UserItem updateUser(UpdateUserRequest request) {
            return ClientCalls.blockingUnaryCall(getChannel(), UPDATE_USER, getCallOptions(), request);
        }

        public Empty deleteUser(DeleteUserRequest request) {
            return ClientCalls.blockingUnaryCall(getChannel(), DELETE_USER, getCallOptions(), request);
        }
    }

    public abstract static class UserServiceImplBase implements BindableService {

        public void listUsers(ListUsersRequest request,
                              StreamObserver<ListUsersResponse> responseObserver) {
            ServerCalls.asyncUnimplementedUnaryCall(LIST_USERS, responseObserver);
        }

        public void getUser(GetUserRequest request, StreamObserver<UserItem> responseObserver) {
            ServerCalls.asyncUnimplementedUnaryCall(GET_USER, responseObserver);
        }

        public void createUser(CreateUserRequest request,
                               StreamObserver<UserItem> responseObserver) {
            ServerCalls.asyncUnimplementedUnaryCall(CREATE_USER, responseObserver);
        }

        public void updateUser(UpdateUserRequest request,
                               StreamObserver<UserItem> responseObserver) {
            ServerCalls.asyncUnimplementedUnaryCall(UPDATE_USER, responseObserver);
        }

        public void deleteUser(DeleteUserRequest request,
                               StreamObserver<Empty> responseObserver) {
            ServerCalls.asyncUnimplementedUnaryCall(DELETE_USER, responseObserver);
        }

        @Override
        public final ServerServiceDefinition bindService() {
            return ServerServiceDefinition.builder(SERVICE_NAME)
                    .addMethod(LIST_USERS, ServerCalls.asyncUnaryCall(new MethodHandlers(this, 0)))
                    .addMethod(GET_USER, ServerCalls.asyncUnaryCall(new MethodHandlers(this, 1)))
                    .addMethod(CREATE_USER, ServerCalls.asyncUnaryCall(new MethodHandlers(this, 2)))
                    .addMethod(UPDATE_USER, ServerCalls.asyncUnaryCall(new MethodHandlers(this, 3)))
                    .addMethod(DELETE_USER, ServerCalls.asyncUnaryCall(new MethodHandlers(this, 4)))
                    .build();
        }
    }

    private static final class MethodHandlers<ReqT, RespT>
            implements ServerCalls.UnaryMethod<ReqT, RespT> {

        private final UserServiceImplBase service;
        private final int methodId;

        private MethodHandlers(UserServiceImplBase service, int methodId) {
            this.service = service;
            this.methodId = methodId;
        }

        @SuppressWarnings("unchecked")
        @Override
        public void invoke(ReqT request, StreamObserver<RespT> responseObserver) {
            switch (methodId) {
                case 0 -> service.listUsers((ListUsersRequest) request,
                        (StreamObserver<ListUsersResponse>) responseObserver);
                case 1 -> service.getUser((GetUserRequest) request,
                        (StreamObserver<UserItem>) responseObserver);
                case 2 -> service.createUser((CreateUserRequest) request,
                        (StreamObserver<UserItem>) responseObserver);
                case 3 -> service.updateUser((UpdateUserRequest) request,
                        (StreamObserver<UserItem>) responseObserver);
                case 4 -> service.deleteUser((DeleteUserRequest) request,
                        (StreamObserver<Empty>) responseObserver);
                default -> throw new AssertionError("Unknown method id " + methodId);
            }
        }
    }
}