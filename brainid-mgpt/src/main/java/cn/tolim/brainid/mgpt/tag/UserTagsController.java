package cn.tolim.brainid.mgpt.tag;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.mgpt.support.PageResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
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

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/user-tags")
public class UserTagsController {

    private final UserTagApplicationService service;

    public UserTagsController(UserTagApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "分页查询用户标签")
    @GetMapping
    public PageResult<UserTagViews.UserTagView> fetch(
            @RequestParam(name = "page", required = false) Integer page,
            @RequestParam(name = "size", required = false) Integer size,
            @RequestParam(name = "name", required = false) String name,
            @CurrentUser UserInfo currentUser) {
        return service.fetch(page, size, name, currentUser);
    }

    @Operation(summary = "创建用户标签")
    @PostMapping
    public ResponseEntity<UserTagViews.UserTagView> create(
            @Valid @RequestBody UserTagViews.UserTagRequest request,
            @CurrentUser UserInfo currentUser) {
        UserTagViews.UserTagView created = service.create(request, currentUser);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri()).body(created);
    }

    @Operation(summary = "更新用户标签")
    @PutMapping("/{id}")
    public UserTagViews.UserTagView update(@PathVariable String id,
                                           @Valid @RequestBody UserTagViews.UserTagRequest request,
                                           @CurrentUser UserInfo currentUser) {
        return service.update(id, request, currentUser);
    }

    @Operation(summary = "删除用户标签")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id,
                                       @CurrentUser UserInfo currentUser) {
        service.delete(id, currentUser);
        return ResponseEntity.noContent().build();
    }
}