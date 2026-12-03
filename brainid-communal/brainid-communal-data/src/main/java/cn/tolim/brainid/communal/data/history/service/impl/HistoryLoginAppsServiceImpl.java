package cn.tolim.brainid.communal.data.history.service.impl;

import cn.tolim.brainid.communal.data.history.entity.HistoryLoginApps;
import cn.tolim.brainid.communal.data.history.mapper.HistoryLoginAppsMapper;
import cn.tolim.brainid.communal.data.history.service.HistoryLoginAppsService;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.springframework.stereotype.Repository;

@Repository
public class HistoryLoginAppsServiceImpl extends JpaServiceImpl<HistoryLoginAppsMapper, HistoryLoginApps, String> implements HistoryLoginAppsService {

    @Override
    public boolean insert(HistoryLoginApps loginAppsHistory) {
        new Thread(new HistoryLoginAppsRunnable(getMapper(), loginAppsHistory)).start();
        return true;
    }

    public class HistoryLoginAppsRunnable implements Runnable {

        HistoryLoginAppsMapper historyLoginAppsMapper;

        HistoryLoginApps loginAppsHistory;

        public HistoryLoginAppsRunnable(HistoryLoginAppsMapper historyLoginAppsMapper,
                                        HistoryLoginApps loginAppsHistory) {
            super();
            this.historyLoginAppsMapper = historyLoginAppsMapper;
            this.loginAppsHistory = loginAppsHistory;
        }

        @Override
        public void run() {
            historyLoginAppsMapper.insert(loginAppsHistory);
        }

    }
}
