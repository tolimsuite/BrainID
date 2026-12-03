package cn.tolim.brainid.communal.data.history.service;

import cn.tolim.brainid.communal.data.history.entity.HistoryLogin;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;

public interface HistoryLoginService extends IJpaService<HistoryLogin, String> {

    public JpaPageResults<HistoryLogin> queryOnlineSession(HistoryLogin historyLogin);

    public void login(HistoryLogin historyLogin);
}
