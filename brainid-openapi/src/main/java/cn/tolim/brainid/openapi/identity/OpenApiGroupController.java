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
import java.util.List;

@Tag(name = "Open API 用户组")
@RestController
@RequestMapping("/open/idm/Groups")
public class OpenApiGroupController {

    private final OpenApiGroupService groupService;

    public OpenApiGroupController(OpenApiGroupService groupService) {
        this.groupService = groupService;
    }

    @Operation(summary = "查询用户组", operationId = "openApiGroupList")
    @GetMapping
    public OpenApiPage<GroupView> list(@RequestParam(defaultValue = "1") int page,
                                       @RequestParam(defaultValue = "20") int size,
                                       @RequestParam(required = false) String name,
                                       HttpServletRequest request) {
        return groupService.list(OpenApiTenant.require(request), name, page, size);
    }

    @Operation(summary = "读取用户组", operationId = "openApiGroupGet")
    @GetMapping("/{id}")
    public GroupView get(@PathVariable String id, HttpServletRequest request) {
        return groupService.get(OpenApiTenant.require(request), id);
    }

    @Operation(summary = "创建用户组", operationId = "openApiGroupCreate")
    @PostMapping
    public ResponseEntity<GroupView> create(@Valid @RequestBody GroupCreateRequest body,
                                            HttpServletRequest request) {
        GroupView created = groupService.create(OpenApiTenant.require(request), body);
        return ResponseEntity.created(location(created.id())).body(created);
    }

    @Operation(summary = "更新用户组", operationId = "openApiGroupUpdate")
    @PutMapping("/{id}")
    public GroupView update(@PathVariable String id,
                            @Valid @RequestBody GroupUpdateRequest body,
                            HttpServletRequest request) {
        return groupService.update(OpenApiTenant.require(request), id, body);
    }

    @Operation(summary = "删除用户组", operationId = "openApiGroupDelete")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id, HttpServletRequest request) {
        groupService.delete(OpenApiTenant.require(request), id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "查询用户组成员", operationId = "openApiGroupMemberList")
    @GetMapping("/{id}/members")
    public OpenApiPage<GroupMemberView> members(@PathVariable String id,
                                                @RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "20") int size,
                                                HttpServletRequest request) {
        return groupService.members(OpenApiTenant.require(request), id, page, size);
    }

    @Operation(summary = "添加用户组成员", operationId = "openApiGroupMemberAdd")
    @PostMapping("/{id}/members")
    public OpenApiPage<GroupMemberView> addMembers(
            @PathVariable String id,
            @Valid @RequestBody GroupMemberAddRequest body,
            HttpServletRequest request) {
        return groupService.addMembers(OpenApiTenant.require(request), id, body);
    }

    @Operation(summary = "移除用户组成员", operationId = "openApiGroupMemberRemove")
    @DeleteMapping("/{id}/members")
    public ResponseEntity<Void> removeMembers(@PathVariable String id,
                                              @RequestParam List<String> memberIds,
                                              HttpServletRequest request) {
        groupService.removeMembers(OpenApiTenant.require(request), id, memberIds);
        return ResponseEntity.noContent().build();
    }

    private static URI location(String id) {
        return ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(id)
                .toUri();
    }
}