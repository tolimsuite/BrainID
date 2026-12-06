package cn.tolim.brainid.mgpt.session;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/access/session")
public class SessionController {

    private final SessionApplicationService sessionApplicationService;

    public SessionController(SessionApplicationService sessionApplicationService) {
        this.sessionApplicationService = sessionApplicationService;
    }

    @Operation(summary = "分页查询登录历史")
    @GetMapping("/fetch")
    public ApiEnvelope<PageResult<SessionViews.HistoryLoginView>> fetch(
            SessionViews.SessionQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                sessionApplicationService.fetch(query, currentUser));
    }

    @Operation(summary = "获取会话策略摘要")
    @GetMapping("/policy")
    public ApiEnvelope<SessionViews.SessionPolicySummary> policy(
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(sessionApplicationService.policy(currentUser));
    }

    @Operation(summary = "终止会话")
    @PostMapping("/terminate")
    public ApiEnvelope<Void> terminate(@RequestParam String ids,
                                       @CurrentUser UserInfo currentUser) {
        sessionApplicationService.terminate(ids, currentUser);
        return ApiEnvelope.success();
    }
}