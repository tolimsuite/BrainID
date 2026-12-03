package cn.tolim.brainid.mgpt.history;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.data.history.entity.HistoryConnector;
import cn.tolim.brainid.communal.data.history.entity.HistoryLogin;
import cn.tolim.brainid.communal.data.history.entity.HistoryLoginApps;
import cn.tolim.brainid.communal.data.history.entity.HistorySynchronizer;
import cn.tolim.brainid.communal.data.history.entity.HistorySystemLogs;
import cn.tolim.brainid.communal.data.history.service.HistoryConnectorService;
import cn.tolim.brainid.communal.data.history.service.HistoryLoginAppsService;
import cn.tolim.brainid.communal.data.history.service.HistoryLoginService;
import cn.tolim.brainid.communal.data.history.service.HistorySynchronizerService;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.stereotype.Service;

@Service
public class HistoryApplicationService {

    private final HistoryConnectorService connectorService;
    private final HistoryLoginAppsService loginAppsService;
    private final HistoryLoginService loginService;
    private final HistorySynchronizerService synchronizerService;
    private final HistorySystemLogsService systemLogsService;
    private final AdminDtoMapper dtoMapper;

    public HistoryApplicationService(
            HistoryConnectorService connectorService,
            HistoryLoginAppsService loginAppsService,
            HistoryLoginService loginService,
            HistorySynchronizerService synchronizerService,
            HistorySystemLogsService systemLogsService,
            AdminDtoMapper dtoMapper) {
        this.connectorService = connectorService;
        this.loginAppsService = loginAppsService;
        this.loginService = loginService;
        this.synchronizerService = synchronizerService;
        this.systemLogsService = systemLogsService;
        this.dtoMapper = dtoMapper;
    }

    public PageResult<HistoryViews.ConnectorHistory> connectors(
            HistoryViews.HistoryQuery query, UserInfo currentUser) {
        HistoryConnector filter = dtoMapper.entity(query, HistoryConnector.class);
        filter.setInstId(currentUser.getInstId());
        return PageResult.from(connectorService.fetchPageResults(filter),
                source -> dtoMapper.view(source,
                        HistoryViews.ConnectorHistory.class));
    }

    public PageResult<HistoryViews.LoginAppsHistory> loginApps(
            HistoryViews.HistoryQuery query, UserInfo currentUser) {
        HistoryLoginApps filter = dtoMapper.entity(query, HistoryLoginApps.class);
        filter.setId(null);
        filter.setInstId(currentUser.getInstId());
        return PageResult.from(loginAppsService.fetchPageResults(filter),
                source -> dtoMapper.view(source,
                        HistoryViews.LoginAppsHistory.class));
    }

    public PageResult<HistoryViews.LoginHistory> logins(
            HistoryViews.HistoryQuery query, UserInfo currentUser) {
        HistoryLogin filter = dtoMapper.entity(query, HistoryLogin.class);
        filter.setInstId(currentUser.getInstId());
        return PageResult.from(loginService.fetchPageResults(filter),
                source -> dtoMapper.view(source,
                        HistoryViews.LoginHistory.class));
    }

    public PageResult<HistoryViews.SynchronizerHistory> synchronizers(
            HistoryViews.HistoryQuery query, UserInfo currentUser) {
        HistorySynchronizer filter = dtoMapper.entity(
                query, HistorySynchronizer.class);
        filter.setInstId(currentUser.getInstId());
        return PageResult.from(synchronizerService.fetchPageResults(filter),
                source -> dtoMapper.view(source,
                        HistoryViews.SynchronizerHistory.class));
    }

    public PageResult<HistoryViews.SystemLog> systemLogs(
            HistoryViews.HistoryQuery query, UserInfo currentUser) {
        HistorySystemLogs filter = dtoMapper.entity(
                query, HistorySystemLogs.class);
        filter.setInstId(currentUser.getInstId());
        return PageResult.from(systemLogsService.fetchPageResults(filter),
                source -> dtoMapper.view(source,
                        HistoryViews.SystemLog.class));
    }
}
