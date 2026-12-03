package cn.tolim.brainid.mgpt.permission;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/permissions/resources")
public class ResourcesController {

    private final PermissionApplicationService permissionApplicationService;

    public ResourcesController(
            PermissionApplicationService permissionApplicationService) {
        this.permissionApplicationService = permissionApplicationService;
    }

    @GetMapping("/fetch")
    public ApiEnvelope<PageResult<PermissionViews.ResourceView>> fetch(
            @ModelAttribute PermissionViews.ResourceQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                permissionApplicationService.resources(query, currentUser));
    }

    @GetMapping("/query")
    public ApiEnvelope<List<PermissionViews.ResourceView>> query(
            @ModelAttribute PermissionViews.ResourceQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                permissionApplicationService.queryResources(query, currentUser));
    }

    @GetMapping("/get/{id}")
    public ApiEnvelope<PermissionViews.ResourceView> get(
            @PathVariable String id,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(permissionApplicationService.resource(id, currentUser));
    }

    @PostMapping("/add")
    public ApiEnvelope<Void> add(@RequestBody PermissionViews.ResourceView request,
                                 @CurrentUser UserInfo currentUser) {
        permissionApplicationService.createResource(request, currentUser);
        return ApiEnvelope.success();
    }

    @PutMapping("/update")
    public ApiEnvelope<Void> update(
            @RequestBody PermissionViews.ResourceView request,
            @CurrentUser UserInfo currentUser) {
        permissionApplicationService.updateResource(request, currentUser);
        return ApiEnvelope.success();
    }

    @DeleteMapping("/delete")
    public ApiEnvelope<Void> delete(@RequestParam List<String> ids,
                                    @CurrentUser UserInfo currentUser) {
        permissionApplicationService.deleteResources(ids, currentUser);
        return ApiEnvelope.success();
    }

    @GetMapping("/tree")
    public ApiEnvelope<PermissionViews.TreeAttributesView> tree(
            @ModelAttribute PermissionViews.ResourceQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                permissionApplicationService.resourceTree(query, currentUser));
    }
}
