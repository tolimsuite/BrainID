package cn.tolim.brainid.communal.data.history.service.impl;

import cn.tolim.brainid.communal.data.history.entity.HistorySynchronizer;
import cn.tolim.brainid.communal.data.history.mapper.HistorySynchronizerMapper;
import cn.tolim.brainid.communal.data.history.service.HistorySynchronizerService;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.springframework.stereotype.Repository;

@Repository
public class HistorySynchronizerServiceImpl extends JpaServiceImpl<HistorySynchronizerMapper, HistorySynchronizer, String> implements HistorySynchronizerService {

}
