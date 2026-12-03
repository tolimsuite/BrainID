package cn.tolim.brainid.mgpt.session;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/access/session")
public class SessionController {

    private final SessionApplicationService sessionApplicationService;

    public SessionController(SessionApplicationService sessionApplicationService) {
        this.sessionApplicationService = sessionApplicationService;
    }

    @GetMapping("/fetch")
    public ApiEnvelope<PageResult<SessionViews.HistoryLoginView>> fetch(
            SessionViews.SessionQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                sessionApplicationService.fetch(query, currentUser));
    }

    @PostMapping("/terminate")
    public ApiEnvelope<Void> terminate(@RequestParam String ids,
                                       @CurrentUser UserInfo currentUser) {
        sessionApplicationService.terminate(ids, currentUser);
        return ApiEnvelope.success();
    }
}
