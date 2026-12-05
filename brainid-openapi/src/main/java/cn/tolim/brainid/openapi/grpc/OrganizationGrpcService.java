package cn.tolim.brainid.openapi.grpc;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.openapi.grpc.v1.CreateOrganizationRequest;
import cn.tolim.brainid.openapi.grpc.v1.DeleteOrganizationRequest;
import cn.tolim.brainid.openapi.grpc.v1.GetOrganizationRequest;
import cn.tolim.brainid.openapi.grpc.v1.ListOrganizationsRequest;
import cn.tolim.brainid.openapi.grpc.v1.ListOrganizationsResponse;
import cn.tolim.brainid.openapi.grpc.v1.OrganizationItem;
import cn.tolim.brainid.openapi.grpc.v1.OrganizationServiceGrpc;
import cn.tolim.brainid.openapi.grpc.v1.UpdateOrganizationRequest;
import cn.tolim.brainid.openapi.identity.OpenApiOrganizationService;
import cn.tolim.brainid.openapi.identity.OpenApiPage;
import cn.tolim.brainid.openapi.identity.OrganizationCreateRequest;
import cn.tolim.brainid.openapi.identity.OrganizationUpdateRequest;
import cn.tolim.brainid.openapi.identity.OrganizationView;
import com.google.protobuf.Empty;
import io.grpc.stub.StreamObserver;
import jakarta.validation.Validator;
import org.springframework.stereotype.Component;

@Component
public class OrganizationGrpcService extends OrganizationServiceGrpc.OrganizationServiceImplBase {

    private final OpenApiOrganizationService organizationService;
    private final Validator validator;

    public OrganizationGrpcService(OpenApiOrganizationService organizationService,
                                   Validator validator) {
        this.organizationService = organizationService;
        this.validator = validator;
    }

    @Override
    public void listOrganizations(ListOrganizationsRequest request,
                                  StreamObserver<ListOrganizationsResponse> observer) {
        GrpcUnaryResponder.respond(observer, () -> {
            OpenApiPage<OrganizationView> page = organizationService.list(instId(),
                    request.getName(), null, request.getPage(), request.getSize());
            ListOrganizationsResponse.Builder response =
                    ListOrganizationsResponse.newBuilder().setPage(GrpcValues.page(page));
            page.items().forEach(view -> response.addItems(item(view)));
            return response.build();
        });
    }

    @Override
    public void getOrganization(GetOrganizationRequest request,
                                StreamObserver<OrganizationItem> observer) {
        GrpcUnaryResponder.respond(observer, () -> {
            GrpcValidation.validate(validator, new GrpcIdentifier(request.getId()));
            return item(organizationService.get(instId(), request.getId()));
        });
    }

    @Override
    public void createOrganization(CreateOrganizationRequest request,
                                   StreamObserver<OrganizationItem> observer) {
        GrpcUnaryResponder.respond(observer, () -> {
            OrganizationCreateRequest createRequest = new OrganizationCreateRequest(
                    request.getName(), request.getCode(), request.getParentId());
            GrpcValidation.validate(validator, createRequest);
            return item(organizationService.create(instId(), createRequest));
        });
    }

    @Override
    public void updateOrganization(UpdateOrganizationRequest request,
                                   StreamObserver<OrganizationItem> observer) {
        GrpcUnaryResponder.respond(observer, () -> {
            GrpcValidation.validate(validator, new GrpcIdentifier(request.getId()));
            if (request.hasActive()) {
                throw new ValidationException("ORGANIZATION_ACTIVE_UNSUPPORTED",
                        "Organization activation cannot be changed through this API");
            }
            OrganizationUpdateRequest updateRequest = new OrganizationUpdateRequest(
                    GrpcValues.optional(request.getName()),
                    GrpcValues.optional(request.getCode()),
                    GrpcValues.optional(request.getParentId()));
            GrpcValidation.validate(validator, updateRequest);
            return item(organizationService.update(instId(), request.getId(), updateRequest));
        });
    }

    @Override
    public void deleteOrganization(DeleteOrganizationRequest request,
                                   StreamObserver<Empty> observer) {
        GrpcUnaryResponder.respond(observer, () -> {
            GrpcValidation.validate(validator, new GrpcIdentifier(request.getId()));
            organizationService.delete(instId(), request.getId());
            return Empty.getDefaultInstance();
        });
    }

    private static String instId() {
        return GrpcCallContext.requirePrincipal().instId();
    }

    private static OrganizationItem item(OrganizationView view) {
        return OrganizationItem.newBuilder()
                .setId(view.id())
                .setName(GrpcValues.text(view.name()))
                .setCode(GrpcValues.text(view.code()))
                .setParentId(GrpcValues.text(view.parentId()))
                .setStatus(view.status())
                .build();
    }
}