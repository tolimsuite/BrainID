package cn.tolim.brainid.communal.data.history.mapper;


import cn.tolim.brainid.communal.data.history.entity.HistoryLogin;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;

import java.util.List;

public interface HistoryLoginMapper extends IJpaMapper<HistoryLogin, String> {

    public List<HistoryLogin> queryOnlineSession(HistoryLogin historyLogin);

}
