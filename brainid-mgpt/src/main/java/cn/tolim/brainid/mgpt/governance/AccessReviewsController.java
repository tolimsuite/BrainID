package cn.tolim.brainid.mgpt.governance;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.mgpt.support.PageResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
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
@RequestMapping("/governance/reviews")
public class AccessReviewsController {

    private final AccessReviewApplicationService service;

    public AccessReviewsController(AccessReviewApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "分页查询访问复核任务")
    @GetMapping
    public PageResult<GovernanceViews.AccessReviewView> fetch(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @CurrentUser UserInfo currentUser) {
        return service.reviews(page, size, currentUser);
    }

    @Operation(summary = "查询访问复核任务详情")
    @GetMapping("/{id}")
    public GovernanceViews.AccessReviewView get(@PathVariable String id,
                                                @CurrentUser UserInfo currentUser) {
        return service.review(id, currentUser);
    }

    @Operation(summary = "分页查询复核条目")
    @GetMapping("/{id}/items")
    public PageResult<GovernanceViews.AccessReviewItemView> items(
            @PathVariable String id,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @CurrentUser UserInfo currentUser) {
        return service.items(id, page, size, currentUser);
    }

    @Operation(summary = "创建访问复核任务")
    @PostMapping
    public ResponseEntity<GovernanceViews.AccessReviewView> create(
            @Valid @RequestBody GovernanceViews.AccessReviewRequest request,
            @CurrentUser UserInfo currentUser) {
        GovernanceViews.AccessReviewView created = service.create(request, currentUser);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @Operation(summary = "复核条目作出决策")
    @PostMapping("/{id}/items/{itemId}/decision")
    public GovernanceViews.AccessReviewItemView decide(
            @PathVariable String id,
            @PathVariable String itemId,
            @Valid @RequestBody GovernanceViews.ReviewDecisionRequest request,
            @CurrentUser UserInfo currentUser) {
        return service.decide(id, itemId, request, currentUser);
    }

    @Operation(summary = "关闭访问复核任务")
    @PostMapping("/{id}/close")
    public GovernanceViews.AccessReviewView close(@PathVariable String id,
                                                  @CurrentUser UserInfo currentUser) {
        return service.close(id, currentUser);
    }
}