package cn.tolim.brainid.communal.data.history.service;

import cn.tolim.brainid.communal.data.history.entity.HistorySystemLogs;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;

public interface HistorySystemLogsService extends IJpaService<HistorySystemLogs, String> {

    public void insert(String topic, Object entity, String action, String result, UserInfo operator);

    public void insert(String topic, String message, String action, String result, UserInfo operator, Object entity);

}
