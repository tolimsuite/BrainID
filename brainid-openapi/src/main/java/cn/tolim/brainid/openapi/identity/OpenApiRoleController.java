package cn.tolim.brainid.openapi.identity;

import cn.tolim.brainid.communal.identity.scim.OpenApiTenant;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Open API 角色")
@RestController
@RequestMapping("/open/idm/Roles")
public class OpenApiRoleController {

    private final OpenApiRoleService roleService;

    public OpenApiRoleController(OpenApiRoleService roleService) {
        this.roleService = roleService;
    }

    @Operation(summary = "查询角色", operationId = "openApiRoleList")
    @GetMapping
    public OpenApiPage<RoleView> list(@RequestParam(defaultValue = "1") int page,
                                      @RequestParam(defaultValue = "20") int size,
                                      @RequestParam(required = false) String appId,
                                      HttpServletRequest request) {
        return roleService.list(OpenApiTenant.require(request), appId, page, size);
    }
}