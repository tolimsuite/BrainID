package cn.tolim.brainid.openapi.grpc;

import cn.tolim.brainid.openapi.grpc.v1.CreateUserRequest;
import cn.tolim.brainid.openapi.grpc.v1.DeleteUserRequest;
import cn.tolim.brainid.openapi.grpc.v1.GetUserRequest;
import cn.tolim.brainid.openapi.grpc.v1.ListUsersRequest;
import cn.tolim.brainid.openapi.grpc.v1.ListUsersResponse;
import cn.tolim.brainid.openapi.grpc.v1.UpdateUserRequest;
import cn.tolim.brainid.openapi.grpc.v1.UserItem;
import cn.tolim.brainid.openapi.grpc.v1.UserServiceGrpc;
import cn.tolim.brainid.openapi.identity.OpenApiPage;
import cn.tolim.brainid.openapi.identity.OpenApiUserService;
import cn.tolim.brainid.openapi.identity.UserCreateRequest;
import cn.tolim.brainid.openapi.identity.UserUpdateRequest;
import cn.tolim.brainid.openapi.identity.UserView;
import com.google.protobuf.Empty;
import com.google.protobuf.Timestamp;
import io.grpc.stub.StreamObserver;
import jakarta.validation.Validator;
import org.springframework.stereotype.Component;

import java.util.Date;

@Component
public class UserGrpcService extends UserServiceGrpc.UserServiceImplBase {

    private final OpenApiUserService userService;
    private final Validator validator;

    public UserGrpcService(OpenApiUserService userService, Validator validator) {
        this.userService = userService;
        this.validator = validator;
    }

    @Override
    public void listUsers(ListUsersRequest request, StreamObserver<ListUsersResponse> observer) {
        GrpcUnaryResponder.respond(observer, () -> {
            OpenApiPage<UserView> page = userService.list(instId(),
                    request.getUserName(), request.getEmail(), request.getMobile(),
                    request.getPage(), request.getSize());
            ListUsersResponse.Builder response =
                    ListUsersResponse.newBuilder().setPage(GrpcValues.page(page));
            page.items().forEach(view -> response.addItems(item(view)));
            return response.build();
        });
    }

    @Override
    public void getUser(GetUserRequest request, StreamObserver<UserItem> observer) {
        GrpcUnaryResponder.respond(observer, () -> {
            GrpcValidation.validate(validator, new GrpcIdentifier(request.getId()));
            return item(userService.get(instId(), request.getId()));
        });
    }

    @Override
    public void createUser(CreateUserRequest request, StreamObserver<UserItem> observer) {
        GrpcUnaryResponder.respond(observer, () -> {
            UserCreateRequest createRequest = new UserCreateRequest(request.getUsername(),
                    request.getPassword(), request.getDisplayName(), request.getEmail(),
                    request.getMobile(), request.getOrgId(), request.getActive());
            GrpcValidation.validate(validator, createRequest);
            return item(userService.create(instId(), createRequest));
        });
    }

    @Override
    public void updateUser(UpdateUserRequest request, StreamObserver<UserItem> observer) {
        GrpcUnaryResponder.respond(observer, () -> {
            GrpcValidation.validate(validator, new GrpcIdentifier(request.getId()));
            UserUpdateRequest updateRequest = new UserUpdateRequest(
                    GrpcValues.optional(request.getDisplayName()),
                    GrpcValues.optional(request.getEmail()),
                    GrpcValues.optional(request.getMobile()),
                    GrpcValues.optional(request.getOrgId()),
                    request.hasActive() ? request.getActive().getValue() : null);
            GrpcValidation.validate(validator, updateRequest);
            return item(userService.update(instId(), request.getId(), updateRequest));
        });
    }

    @Override
    public void deleteUser(DeleteUserRequest request, StreamObserver<Empty> observer) {
        GrpcUnaryResponder.respond(observer, () -> {
            GrpcValidation.validate(validator, new GrpcIdentifier(request.getId()));
            userService.delete(instId(), request.getId());
            return Empty.getDefaultInstance();
        });
    }

    private static String instId() {
        return GrpcCallContext.requirePrincipal().instId();
    }

    private static UserItem item(UserView view) {
        return UserItem.newBuilder()
                .setId(view.id())
                .setUsername(GrpcValues.text(view.username()))
                .setDisplayName(GrpcValues.text(view.displayName()))
                .setEmail(GrpcValues.text(view.email()))
                .setMobile(GrpcValues.text(view.mobile()))
                .setOrgId(GrpcValues.text(view.orgId()))
                .setActive(view.active())
                .setStatus(view.status())
                .setCreatedDate(timestamp(view.createdDate()))
                .build();
    }

    private static Timestamp timestamp(Date value) {
        long millis = value.getTime();
        return Timestamp.newBuilder()
                .setSeconds(Math.floorDiv(millis, 1_000L))
                .setNanos((int) Math.floorMod(millis, 1_000L) * 1_000_000)
                .build();
    }
}