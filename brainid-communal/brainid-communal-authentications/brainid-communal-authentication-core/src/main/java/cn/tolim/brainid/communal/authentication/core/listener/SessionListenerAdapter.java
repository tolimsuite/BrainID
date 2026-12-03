package cn.tolim.brainid.communal.authentication.core.listener;

import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.core.util.date.DateUtils;
import cn.tolim.brainid.communal.data.history.entity.HistoryLogin;
import cn.tolim.brainid.communal.web.schedule.ScheduleAdapter;
import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Serializable;
import java.util.Date;

public class SessionListenerAdapter extends ScheduleAdapter implements Job, Serializable {
    static final Logger logger = LoggerFactory.getLogger(SessionListenerAdapter.class);

    private static final long serialVersionUID = 4782358765969474833L;

    transient SessionManager sessionManager;

    Integer category;

    @Override
    public void execute(JobExecutionContext context) throws JobExecutionException {
        if (jobStatus == JOBSTATUS.RUNNING) {
            return;
        }
        init(context);

        logger.debug("running ... ");
        jobStatus = JOBSTATUS.RUNNING;
        try {
            if (sessionManager != null) {
                int sessionCount = 0;
                for (HistoryLogin login : sessionManager.querySessions(category)) {
                    Session session = sessionManager.get(login.getSessionId());
                    if (session == null) {
                        logger.debug("TimeOut user {} session {}  Login at {} and  at {} .",
                                login.getUsername(),
                                login.getId(),
                                login.getLoginTime(),
                                DateUtils.formatDateTime(new Date())
                        );
                        sessionManager.terminate(
                                login.getSessionId(),
                                login.getUserId(),
                                login.getUsername());
                    } else {
                        logger.debug("user {} session {} Login at {} , Last Access at {} will Expired at {}.",
                                login.getUsername(),
                                login.getId(),
                                session.getStartTimestamp(),
                                session.getLastAccessTime(),
                                session.getExpiredTime()
                        );
                        sessionCount++;
                    }
                }
                logger.debug("current session count {} .", sessionCount);
            }
            logger.debug("finished  ");
            jobStatus = JOBSTATUS.FINISHED;
        } catch (Exception e) {
            jobStatus = JOBSTATUS.ERROR;
            logger.error("Exception ", e);
        }

    }

    @Override
    protected void init(JobExecutionContext context) {
        super.init(context);
        if (sessionManager == null) {
            sessionManager = getParameter("sessionManager", SessionManager.class);
            category = getParameter("category", Integer.class);
        }
    }
}
