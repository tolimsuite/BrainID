package cn.tolim.brainid.openapi.grpc;

import cn.tolim.brainid.openapi.grpc.v1.GetGroupRequest;
import cn.tolim.brainid.openapi.grpc.v1.GroupItem;
import cn.tolim.brainid.openapi.grpc.v1.GroupServiceGrpc;
import cn.tolim.brainid.openapi.grpc.v1.ListGroupsRequest;
import cn.tolim.brainid.openapi.grpc.v1.ListGroupsResponse;
import cn.tolim.brainid.openapi.identity.GroupView;
import cn.tolim.brainid.openapi.identity.OpenApiGroupService;
import cn.tolim.brainid.openapi.identity.OpenApiPage;
import io.grpc.stub.StreamObserver;
import jakarta.validation.Validator;
import org.springframework.stereotype.Component;

@Component
public class GroupGrpcService extends GroupServiceGrpc.GroupServiceImplBase {

    private final OpenApiGroupService groupService;
    private final Validator validator;

    public GroupGrpcService(OpenApiGroupService groupService, Validator validator) {
        this.groupService = groupService;
        this.validator = validator;
    }

    @Override
    public void listGroups(ListGroupsRequest request, StreamObserver<ListGroupsResponse> observer) {
        GrpcUnaryResponder.respond(observer, () -> {
            OpenApiPage<GroupView> page = groupService.list(instId(), request.getName(),
                    request.getPage(), request.getSize());
            ListGroupsResponse.Builder response =
                    ListGroupsResponse.newBuilder().setPage(GrpcValues.page(page));
            page.items().forEach(view -> response.addItems(item(view)));
            return response.build();
        });
    }

    @Override
    public void getGroup(GetGroupRequest request, StreamObserver<GroupItem> observer) {
        GrpcUnaryResponder.respond(observer, () -> {
            GrpcValidation.validate(validator, new GrpcIdentifier(request.getId()));
            return item(groupService.get(instId(), request.getId()));
        });
    }

    private static String instId() {
        return GrpcCallContext.requirePrincipal().instId();
    }

    private static GroupItem item(GroupView view) {
        return GroupItem.newBuilder()
                .setId(view.id())
                .setName(GrpcValues.text(view.name()))
                .setCode(GrpcValues.text(view.code()))
                .setStatus(view.status())
                .build();
    }
}