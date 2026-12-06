package cn.tolim.brainid.mgpt.group;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/access/groups")
public class GroupsController {

    private final GroupApplicationService service;

    public GroupsController(GroupApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "分页查询用户组")
    @GetMapping(value = "/fetch", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<PageResult<GroupView>> fetch(
            @ModelAttribute GroupQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.fetch(query, currentUser));
    }

    @Operation(summary = "检查用户组是否存在")
    @GetMapping(value = "/query", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> query(@ModelAttribute GroupQuery query,
                                   @CurrentUser UserInfo currentUser) {
        return service.exists(query, currentUser) ? ApiEnvelope.success()
                : ApiEnvelope.failure("No groups found");
    }

    @Operation(summary = "获取用户组详情")
    @GetMapping(value = "/get/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<GroupView> get(@PathVariable String id,
                                      @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.get(id, currentUser));
    }

    @Operation(summary = "获取用户组树")
    @GetMapping(value = "/tree", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<List<GroupTreeNode>> tree(@CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.tree(currentUser));
    }

    @Operation(summary = "新增用户组")
    @PostMapping(value = "/add", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> add(@RequestBody GroupView request,
                                 @CurrentUser UserInfo currentUser) {
        service.create(request, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "更新用户组")
    @PutMapping(value = "/update", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> update(@RequestBody GroupView request,
                                    @CurrentUser UserInfo currentUser) {
        service.update(request, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "删除用户组")
    @DeleteMapping(value = "/delete", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> delete(@RequestParam List<String> ids,
                                    @CurrentUser UserInfo currentUser) {
        service.delete(ids, currentUser);
        return ApiEnvelope.success();
    }
}