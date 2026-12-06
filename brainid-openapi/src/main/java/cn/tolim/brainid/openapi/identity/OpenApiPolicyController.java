package cn.tolim.brainid.openapi.identity;

import cn.tolim.brainid.communal.identity.scim.OpenApiTenant;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Open API 策略")
@RestController
@RequestMapping("/open/idm/Policies")
public class OpenApiPolicyController {

    private final OpenApiPolicyService policyService;

    public OpenApiPolicyController(OpenApiPolicyService policyService) {
        this.policyService = policyService;
    }

    @Operation(summary = "查询策略", operationId = "openApiPolicyList")
    @GetMapping
    public OpenApiPage<PolicyRuleView> list(@RequestParam(defaultValue = "1") int page,
                                            @RequestParam(defaultValue = "20") int size,
                                            @RequestParam(required = false) String ptype,
                                            HttpServletRequest request) {
        return policyService.list(OpenApiTenant.require(request), ptype, page, size);
    }

    @Operation(summary = "校验策略", operationId = "openApiPolicyEnforce")
    @PostMapping("/enforce")
    public PolicyEnforceResult enforce(@Valid @RequestBody PolicyEnforceRequest body,
                                       HttpServletRequest request) {
        return policyService.enforce(OpenApiTenant.require(request), body);
    }
}