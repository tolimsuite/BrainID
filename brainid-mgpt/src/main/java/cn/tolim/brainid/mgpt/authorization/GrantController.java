package cn.tolim.brainid.mgpt.authorization;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/grants")
public class GrantController {

    private final GrantApplicationService service;

    public GrantController(GrantApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "分页查询用户授权")
    @GetMapping(value = "/user-grants", produces = MediaType.APPLICATION_JSON_VALUE)
    public AuthorizationPage<GrantViews.UserGrantView> userGrants(
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) String appId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @CurrentUser UserInfo currentUser) {
        return service.userGrants(userId, appId, page, size, currentUser);
    }

    @Operation(summary = "新增用户授权")
    @PostMapping(value = "/user-grants", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GrantViews.UserGrantView> createUserGrant(
            @Valid @RequestBody GrantViews.UserGrantCreateRequest request,
            @CurrentUser UserInfo currentUser) {
        GrantViews.UserGrantView created = service.createUserGrant(request, currentUser);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @Operation(summary = "删除用户授权")
    @DeleteMapping("/user-grants/{id}")
    public ResponseEntity<Void> deleteUserGrant(@PathVariable String id,
                                                @CurrentUser UserInfo currentUser) {
        service.deleteUserGrant(id, currentUser);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "分页查询项目授权")
    @GetMapping(value = "/project-grants", produces = MediaType.APPLICATION_JSON_VALUE)
    public AuthorizationPage<GrantViews.ProjectGrantView> projectGrants(
            @RequestParam(required = false) String appId,
            @RequestParam(required = false) String orgId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @CurrentUser UserInfo currentUser) {
        return service.projectGrants(appId, orgId, page, size, currentUser);
    }

    @Operation(summary = "新增项目授权")
    @PostMapping(value = "/project-grants", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GrantViews.ProjectGrantView> createProjectGrant(
            @Valid @RequestBody GrantViews.ProjectGrantCreateRequest request,
            @CurrentUser UserInfo currentUser) {
        GrantViews.ProjectGrantView created = service.createProjectGrant(request, currentUser);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @Operation(summary = "删除项目授权")
    @DeleteMapping("/project-grants/{id}")
    public ResponseEntity<Void> deleteProjectGrant(@PathVariable String id,
                                                   @CurrentUser UserInfo currentUser) {
        service.deleteProjectGrant(id, currentUser);
        return ResponseEntity.noContent().build();
    }
}