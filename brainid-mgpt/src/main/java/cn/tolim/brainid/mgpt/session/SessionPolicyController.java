package cn.tolim.brainid.mgpt.session;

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
@RequestMapping("/session-policies")
public class SessionPolicyController {

    private final SessionPolicyApplicationService sessionPolicyApplicationService;

    public SessionPolicyController(
            SessionPolicyApplicationService sessionPolicyApplicationService) {
        this.sessionPolicyApplicationService = sessionPolicyApplicationService;
    }

    @Operation(summary = "分页查询会话策略")
    @GetMapping
    public PageResult<SessionViews.SessionPolicyView> list(
            @RequestParam(name = "page", required = false) Integer page,
            @RequestParam(name = "size", required = false) Integer size,
            @CurrentUser UserInfo currentUser) {
        return sessionPolicyApplicationService.list(page, size, currentUser);
    }

    @Operation(summary = "创建会话策略")
    @PostMapping
    public ResponseEntity<SessionViews.SessionPolicyView> create(
            @Valid @RequestBody SessionViews.SessionPolicyRequest request,
            @CurrentUser UserInfo currentUser) {
        SessionViews.SessionPolicyView created =
                sessionPolicyApplicationService.create(request, currentUser);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri()).body(created);
    }

    @Operation(summary = "更新会话策略")
    @PutMapping("/{id}")
    public SessionViews.SessionPolicyView update(
            @PathVariable("id") String id,
            @Valid @RequestBody SessionViews.SessionPolicyRequest request,
            @CurrentUser UserInfo currentUser) {
        return sessionPolicyApplicationService.update(id, request, currentUser);
    }

    @Operation(summary = "删除会话策略")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") String id,
                                       @CurrentUser UserInfo currentUser) {
        sessionPolicyApplicationService.delete(id, currentUser);
        return ResponseEntity.noContent().build();
    }
}