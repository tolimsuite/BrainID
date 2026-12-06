package cn.tolim.brainid.mgpt.history;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/historys")
public class HistoryController {

    private final HistoryApplicationService historyApplicationService;

    public HistoryController(HistoryApplicationService historyApplicationService) {
        this.historyApplicationService = historyApplicationService;
    }

    @Operation(summary = "分页查询连接器同步历史")
    @GetMapping("/connectorHistory/fetch")
    public ApiEnvelope<PageResult<HistoryViews.ConnectorHistory>> connectors(
            @ModelAttribute HistoryViews.HistoryQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                historyApplicationService.connectors(query, currentUser));
    }

    @Operation(summary = "分页查询登录应用历史")
    @GetMapping("/loginAppsHistory/fetch")
    public ApiEnvelope<PageResult<HistoryViews.LoginAppsHistory>> loginApps(
            @ModelAttribute HistoryViews.HistoryQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                historyApplicationService.loginApps(query, currentUser));
    }

    @Operation(summary = "分页查询登录历史")
    @GetMapping("/loginHistory/fetch")
    public ApiEnvelope<PageResult<HistoryViews.LoginHistory>> logins(
            @ModelAttribute HistoryViews.HistoryQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                historyApplicationService.logins(query, currentUser));
    }

    @Operation(summary = "分页查询同步器历史")
    @GetMapping("/synchronizerHistory/fetch")
    public ApiEnvelope<PageResult<HistoryViews.SynchronizerHistory>> synchronizers(
            @ModelAttribute HistoryViews.HistoryQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                historyApplicationService.synchronizers(query, currentUser));
    }

    @Operation(summary = "分页查询系统日志")
    @GetMapping("/systemLogs/fetch")
    public ApiEnvelope<PageResult<HistoryViews.SystemLog>> systemLogs(
            @ModelAttribute HistoryViews.HistoryQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                historyApplicationService.systemLogs(query, currentUser));
    }
}
