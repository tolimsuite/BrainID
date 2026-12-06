package cn.tolim.brainid.openapi.identity;

import cn.tolim.brainid.communal.identity.scim.OpenApiTenant;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@Tag(name = "Open API 组织")
@RestController
@RequestMapping("/open/idm/Organizations")
public class OpenApiOrganizationController {

    private final OpenApiOrganizationService organizationService;

    public OpenApiOrganizationController(OpenApiOrganizationService organizationService) {
        this.organizationService = organizationService;
    }

    @Operation(summary = "查询组织", operationId = "openApiOrganizationList")
    @GetMapping
    public OpenApiPage<OrganizationView> list(@RequestParam(defaultValue = "1") int page,
                                              @RequestParam(defaultValue = "20") int size,
                                              @RequestParam(required = false) String name,
                                              @RequestParam(required = false) String parentId,
                                              HttpServletRequest request) {
        return organizationService.list(OpenApiTenant.require(request), name, parentId,
                page, size);
    }

    @Operation(summary = "读取组织", operationId = "openApiOrganizationGet")
    @GetMapping("/{id}")
    public OrganizationView get(@PathVariable String id, HttpServletRequest request) {
        return organizationService.get(OpenApiTenant.require(request), id);
    }

    @Operation(summary = "创建组织", operationId = "openApiOrganizationCreate")
    @PostMapping
    public ResponseEntity<OrganizationView> create(
            @Valid @RequestBody OrganizationCreateRequest body,
            HttpServletRequest request) {
        OrganizationView created = organizationService.create(
                OpenApiTenant.require(request), body);
        return ResponseEntity.created(location(created.id())).body(created);
    }

    @Operation(summary = "更新组织", operationId = "openApiOrganizationUpdate")
    @PutMapping("/{id}")
    public OrganizationView update(@PathVariable String id,
                                   @Valid @RequestBody OrganizationUpdateRequest body,
                                   HttpServletRequest request) {
        return organizationService.update(OpenApiTenant.require(request), id, body);
    }

    @Operation(summary = "删除组织", operationId = "openApiOrganizationDelete")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id, HttpServletRequest request) {
        organizationService.delete(OpenApiTenant.require(request), id);
        return ResponseEntity.noContent().build();
    }

    private static URI location(String id) {
        return ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(id)
                .toUri();
    }
}