package cn.tolim.brainid.mgpt.history;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/historys")
public class HistoryController {

    private final HistoryApplicationService historyApplicationService;

    public HistoryController(HistoryApplicationService historyApplicationService) {
        this.historyApplicationService = historyApplicationService;
    }

    @GetMapping("/connectorHistory/fetch")
    public ApiEnvelope<PageResult<HistoryViews.ConnectorHistory>> connectors(
            @ModelAttribute HistoryViews.HistoryQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                historyApplicationService.connectors(query, currentUser));
    }

    @GetMapping("/loginAppsHistory/fetch")
    public ApiEnvelope<PageResult<HistoryViews.LoginAppsHistory>> loginApps(
            @ModelAttribute HistoryViews.HistoryQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                historyApplicationService.loginApps(query, currentUser));
    }

    @GetMapping("/loginHistory/fetch")
    public ApiEnvelope<PageResult<HistoryViews.LoginHistory>> logins(
            @ModelAttribute HistoryViews.HistoryQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                historyApplicationService.logins(query, currentUser));
    }

    @GetMapping("/synchronizerHistory/fetch")
    public ApiEnvelope<PageResult<HistoryViews.SynchronizerHistory>> synchronizers(
            @ModelAttribute HistoryViews.HistoryQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                historyApplicationService.synchronizers(query, currentUser));
    }

    @GetMapping("/systemLogs/fetch")
    public ApiEnvelope<PageResult<HistoryViews.SystemLog>> systemLogs(
            @ModelAttribute HistoryViews.HistoryQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                historyApplicationService.systemLogs(query, currentUser));
    }
}
