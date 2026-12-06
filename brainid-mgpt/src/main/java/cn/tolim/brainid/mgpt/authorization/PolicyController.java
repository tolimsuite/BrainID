package cn.tolim.brainid.mgpt.authorization;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.authorization.ConsoleRole;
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
@RequestMapping("/policies")
public class PolicyController {

    private final PolicyApplicationService service;

    public PolicyController(PolicyApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "分页查询策略")
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public AuthorizationPage<PolicyViews.PolicyView> policies(
            @RequestParam(required = false) String ptype,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @CurrentUser UserInfo currentUser) {
        return service.policies(ptype, page, size, currentUser);
    }

    @Operation(summary = "新增策略")
    @PostMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PolicyViews.PolicyView> create(
            @Valid @RequestBody PolicyViews.PolicyCreateRequest request,
            @CurrentUser UserInfo currentUser) {
        PolicyViews.PolicyView created = service.create(request, currentUser);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @Operation(summary = "删除策略")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id,
                                       @CurrentUser UserInfo currentUser) {
        service.delete(id, currentUser);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "执行策略鉴权判定")
    @PostMapping(value = "/enforce", produces = MediaType.APPLICATION_JSON_VALUE)
    public PolicyViews.EnforceResult enforce(
            @Valid @RequestBody PolicyViews.EnforceRequest request,
            @CurrentUser UserInfo currentUser) {
        return service.enforce(request, currentUser);
    }

    @Operation(summary = "查询主体拥有的角色")
    @GetMapping(value = "/roles", produces = MediaType.APPLICATION_JSON_VALUE)
    public PolicyViews.SubjectRolesView roles(@RequestParam String subject,
                                              @CurrentUser UserInfo currentUser) {
        return service.roles(subject, currentUser);
    }

    @Operation(summary = "查询主体可访问的对象")
    @GetMapping(value = "/objects", produces = MediaType.APPLICATION_JSON_VALUE)
    public PolicyViews.SubjectObjectsView objects(@RequestParam String subject,
                                                  @RequestParam(required = false) String dom,
                                                  @CurrentUser UserInfo currentUser) {
        return service.objects(subject, dom, currentUser);
    }

    @Operation(summary = "查询主体对对象的可执行操作")
    @GetMapping(value = "/actions", produces = MediaType.APPLICATION_JSON_VALUE)
    public PolicyViews.SubjectActionsView actions(@RequestParam String subject,
                                                  @RequestParam(required = false) String dom,
                                                  @RequestParam String obj,
                                                  @CurrentUser UserInfo currentUser) {
        return service.actions(subject, dom, obj, currentUser);
    }

    @Operation(summary = "分页查询控制台成员")
    @GetMapping(value = "/console-members", produces = MediaType.APPLICATION_JSON_VALUE)
    public AuthorizationPage<PolicyViews.ConsoleMemberView> consoleMembers(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @CurrentUser UserInfo currentUser) {
        return service.consoleMembers(page, size, currentUser);
    }

    @Operation(summary = "新增控制台成员")
    @PostMapping(value = "/console-members", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PolicyViews.ConsoleMemberView> addConsoleMember(
            @Valid @RequestBody PolicyViews.ConsoleMemberCreateRequest request,
            @CurrentUser UserInfo currentUser) {
        PolicyViews.ConsoleMemberView created = service.addConsoleMember(request, currentUser);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @Operation(summary = "移除控制台成员")
    @DeleteMapping("/console-members")
    public ResponseEntity<Void> removeConsoleMember(@RequestParam String userId,
                                                    @RequestParam ConsoleRole role,
                                                    @RequestParam String scopeId,
                                                    @CurrentUser UserInfo currentUser) {
        service.removeConsoleMember(userId, role, scopeId, currentUser);
        return ResponseEntity.noContent().build();
    }
}