package cn.tolim.brainid.mgpt.governance;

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

import java.net.URI;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/governance/sod-rules")
public class SodRulesController {

    private final SodRuleApplicationService service;

    public SodRulesController(SodRuleApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "分页查询职责分离规则")
    @GetMapping
    public PageResult<GovernanceViews.SodRuleView> fetch(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @CurrentUser UserInfo currentUser) {
        return service.rules(page, size, currentUser);
    }

    @Operation(summary = "分页查询职责分离违规记录")
    @GetMapping("/violations")
    public PageResult<GovernanceViews.SodViolationView> violations(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @CurrentUser UserInfo currentUser) {
        return service.violations(page, size, currentUser);
    }

    @Operation(summary = "查询职责分离规则详情")
    @GetMapping("/{id}")
    public GovernanceViews.SodRuleView get(@PathVariable String id,
                                           @CurrentUser UserInfo currentUser) {
        return service.rule(id, currentUser);
    }

    @Operation(summary = "创建职责分离规则")
    @PostMapping
    public ResponseEntity<GovernanceViews.SodRuleView> create(
            @Valid @RequestBody GovernanceViews.SodRuleRequest request,
            @CurrentUser UserInfo currentUser) {
        GovernanceViews.SodRuleView created = service.create(request, currentUser);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @Operation(summary = "更新职责分离规则")
    @PutMapping("/{id}")
    public GovernanceViews.SodRuleView update(
            @PathVariable String id,
            @Valid @RequestBody GovernanceViews.SodRuleRequest request,
            @CurrentUser UserInfo currentUser) {
        return service.update(id, request, currentUser);
    }

    @Operation(summary = "删除职责分离规则")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id,
                                       @CurrentUser UserInfo currentUser) {
        service.delete(id, currentUser);
        return ResponseEntity.noContent().build();
    }
}