package cn.tolim.brainid.communal.data.history.service.impl;

import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.history.entity.HistoryLogin;
import cn.tolim.brainid.communal.data.history.mapper.HistoryLoginMapper;
import cn.tolim.brainid.communal.data.history.service.HistoryLoginService;
import org.apache.commons.lang3.StringUtils;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

@Repository
public class HistoryLoginServiceImpl extends JpaServiceImpl<HistoryLoginMapper, HistoryLogin, String> implements HistoryLoginService {
    private static Logger logger = LoggerFactory.getLogger(HistoryLoginServiceImpl.class);

    @Override
    public JpaPageResults<HistoryLogin> queryOnlineSession(HistoryLogin historyLogin) {
        return this.fetchPageResults("queryOnlineSession", historyLogin);
    }

    @Override
    public void login(HistoryLogin historyLogin) {
        historyLogin.setId(WebContext.genId());
        if (StringUtils.isBlank(historyLogin.getInstId())) {
            historyLogin.setInstId("1");
        }
        new Thread(new HistoryLoginRunnable(this, historyLogin)).start();
    }

    public class HistoryLoginRunnable implements Runnable {

        HistoryLoginService historyLoginService;

        HistoryLogin historyLogin;

        public HistoryLoginRunnable(HistoryLoginService historyLoginService, HistoryLogin historyLogin) {
            super();
            this.historyLoginService = historyLoginService;
            this.historyLogin = historyLogin;
        }

        @Override
        public void run() {
            logger.debug("History Login {}", historyLogin);
            this.historyLoginService.insert(historyLogin);
        }
    }
}
