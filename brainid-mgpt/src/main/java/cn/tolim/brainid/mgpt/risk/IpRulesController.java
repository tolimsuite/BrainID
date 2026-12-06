package cn.tolim.brainid.mgpt.risk;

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
@RequestMapping("/config/ip-rules")
public class IpRulesController {

    private final IpRuleApplicationService ipRuleApplicationService;

    public IpRulesController(IpRuleApplicationService ipRuleApplicationService) {
        this.ipRuleApplicationService = ipRuleApplicationService;
    }

    @Operation(summary = "分页查询 IP 规则")
    @GetMapping
    public PageResult<RiskViews.IpRule> list(
            @RequestParam(name = "page", required = false) Integer page,
            @RequestParam(name = "size", required = false) Integer size,
            @CurrentUser UserInfo currentUser) {
        return ipRuleApplicationService.list(page, size, currentUser);
    }

    @Operation(summary = "创建 IP 规则")
    @PostMapping
    public ResponseEntity<RiskViews.IpRule> create(
            @Valid @RequestBody RiskViews.IpRuleRequest request,
            @CurrentUser UserInfo currentUser) {
        RiskViews.IpRule created = ipRuleApplicationService.create(request, currentUser);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri()).body(created);
    }

    @Operation(summary = "更新 IP 规则")
    @PutMapping("/{id}")
    public RiskViews.IpRule update(@PathVariable("id") String id,
                                   @Valid @RequestBody RiskViews.IpRuleRequest request,
                                   @CurrentUser UserInfo currentUser) {
        return ipRuleApplicationService.update(id, request, currentUser);
    }

    @Operation(summary = "删除 IP 规则")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") String id,
                                       @CurrentUser UserInfo currentUser) {
        ipRuleApplicationService.delete(id, currentUser);
        return ResponseEntity.noContent().build();
    }
}