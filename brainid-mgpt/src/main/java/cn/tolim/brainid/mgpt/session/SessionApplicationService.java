package cn.tolim.brainid.mgpt.session;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.history.entity.HistoryLogin;
import cn.tolim.brainid.communal.data.history.service.HistoryLoginService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;
import java.sql.Types;

@Service
public class SessionApplicationService {

    private final HistoryLoginService historyLoginService;
    private final SessionManager sessionManager;
    private final AdminDtoMapper dtoMapper;

    public SessionApplicationService(HistoryLoginService historyLoginService,
                                     SessionManager sessionManager,
                                     AdminDtoMapper dtoMapper) {
        this.historyLoginService = historyLoginService;
        this.sessionManager = sessionManager;
        this.dtoMapper = dtoMapper;
    }

    public PageResult<SessionViews.HistoryLoginView> fetch(
            SessionViews.SessionQuery query, UserInfo currentUser) {
        HistoryLogin filter = dtoMapper.entity(query, HistoryLogin.class);
        filter.setInstId(currentUser.getInstId());
        return PageResult.from(
                historyLoginService.queryOnlineSession(filter),
                source -> dtoMapper.view(source,
                        SessionViews.HistoryLoginView.class));
    }

    public void terminate(String ids, UserInfo currentUser) {
        if (StringUtils.isBlank(ids)) {
            throw new ValidationException("SESSION_IDS_REQUIRED",
                    "At least one session id is required");
        }
        for (String sessionId : Arrays.stream(ids.split(","))
                .map(String::trim)
                .filter(StringUtils::isNotBlank)
                .toList()) {
            if (currentUser.getSessionId() != null
                    && currentUser.getSessionId().contains(sessionId)) {
                continue;
            }
            HistoryLogin target = historyLoginService.findOne(
                    "sessionid = ? and instid = ?",
                    new Object[]{sessionId, currentUser.getInstId()},
                    new int[]{Types.VARCHAR, Types.VARCHAR});
            if (target == null) {
                throw new NotFoundException("SESSION_NOT_FOUND",
                        "Session was not found: " + sessionId);
            }
            sessionManager.terminate(sessionId, target.getUserId(), target.getUsername());
        }
    }
}
