package cn.tolim.brainid.openapi.grpc;

import cn.tolim.brainid.openapi.grpc.v1.EnforcePolicyRequest;
import cn.tolim.brainid.openapi.grpc.v1.EnforcePolicyResponse;
import cn.tolim.brainid.openapi.grpc.v1.ListPoliciesRequest;
import cn.tolim.brainid.openapi.grpc.v1.ListPoliciesResponse;
import cn.tolim.brainid.openapi.grpc.v1.PolicyItem;
import cn.tolim.brainid.openapi.grpc.v1.PolicyServiceGrpc;
import cn.tolim.brainid.openapi.identity.OpenApiPage;
import cn.tolim.brainid.openapi.identity.OpenApiPolicyService;
import cn.tolim.brainid.openapi.identity.PolicyEnforceRequest;
import cn.tolim.brainid.openapi.identity.PolicyRuleView;
import io.grpc.stub.StreamObserver;
import jakarta.validation.Validator;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;

@Component
public class PolicyGrpcService extends PolicyServiceGrpc.PolicyServiceImplBase {

    private final OpenApiPolicyService policyService;
    private final Validator validator;

    public PolicyGrpcService(OpenApiPolicyService policyService, Validator validator) {
        this.policyService = policyService;
        this.validator = validator;
    }

    @Override
    public void listPolicies(ListPoliciesRequest request,
                             StreamObserver<ListPoliciesResponse> observer) {
        GrpcUnaryResponder.respond(observer, () -> {
            OpenApiPage<PolicyRuleView> page = policyService.list(instId(), request.getPtype(),
                    request.getPage(), request.getSize());
            ListPoliciesResponse.Builder response =
                    ListPoliciesResponse.newBuilder().setPage(GrpcValues.page(page));
            page.items().forEach(view -> response.addItems(item(view)));
            return response.build();
        });
    }

    @Override
    public void enforcePolicy(EnforcePolicyRequest request,
                              StreamObserver<EnforcePolicyResponse> observer) {
        GrpcUnaryResponder.respond(observer, () -> {
            PolicyEnforceRequest enforceRequest = new PolicyEnforceRequest(
                    request.getSub(), request.getDom(), request.getObj(), request.getAct(),
                    new LinkedHashMap<String, Object>(request.getContextMap()));
            GrpcValidation.validate(validator, enforceRequest);
            return EnforcePolicyResponse.newBuilder()
                    .setAllowed(policyService.enforce(instId(), enforceRequest).allowed())
                    .build();
        });
    }

    private static String instId() {
        return GrpcCallContext.requirePrincipal().instId();
    }

    private static PolicyItem item(PolicyRuleView view) {
        return PolicyItem.newBuilder()
                .setId(view.id())
                .setPtype(GrpcValues.text(view.ptype()))
                .setV0(GrpcValues.text(view.v0()))
                .setV1(GrpcValues.text(view.v1()))
                .setV2(GrpcValues.text(view.v2()))
                .setV3(GrpcValues.text(view.v3()))
                .setV4(GrpcValues.text(view.v4()))
                .setV5(GrpcValues.text(view.v5()))
                .setConditionExpr(GrpcValues.text(view.conditionExpr()))
                .build();
    }
}