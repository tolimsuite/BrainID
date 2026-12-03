package cn.tolim.brainid.communal.data.history.service.impl;

import cn.tolim.brainid.communal.data.history.entity.HistoryConnector;
import cn.tolim.brainid.communal.data.history.mapper.HistoryConnectorMapper;
import cn.tolim.brainid.communal.data.history.service.HistoryConnectorService;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.springframework.stereotype.Repository;

@Repository
public class HistoryConnectorServiceImpl extends JpaServiceImpl<HistoryConnectorMapper, HistoryConnector, String> implements HistoryConnectorService {

}
