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
@RequestMapping("/config/rate-limits")
public class RateLimitsController {

    private final RateLimitApplicationService rateLimitApplicationService;

    public RateLimitsController(RateLimitApplicationService rateLimitApplicationService) {
        this.rateLimitApplicationService = rateLimitApplicationService;
    }

    @Operation(summary = "分页查询限流规则")
    @GetMapping
    public PageResult<RiskViews.RateLimit> list(
            @RequestParam(name = "page", required = false) Integer page,
            @RequestParam(name = "size", required = false) Integer size,
            @CurrentUser UserInfo currentUser) {
        return rateLimitApplicationService.list(page, size, currentUser);
    }

    @Operation(summary = "创建限流规则")
    @PostMapping
    public ResponseEntity<RiskViews.RateLimit> create(
            @Valid @RequestBody RiskViews.RateLimitRequest request,
            @CurrentUser UserInfo currentUser) {
        RiskViews.RateLimit created = rateLimitApplicationService.create(request, currentUser);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri()).body(created);
    }

    @Operation(summary = "更新限流规则")
    @PutMapping("/{id}")
    public RiskViews.RateLimit update(@PathVariable("id") String id,
                                      @Valid @RequestBody RiskViews.RateLimitRequest request,
                                      @CurrentUser UserInfo currentUser) {
        return rateLimitApplicationService.update(id, request, currentUser);
    }

    @Operation(summary = "删除限流规则")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") String id,
                                       @CurrentUser UserInfo currentUser) {
        rateLimitApplicationService.delete(id, currentUser);
        return ResponseEntity.noContent().build();
    }
}