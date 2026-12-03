package cn.tolim.brainid.communal.data.app.service.impl;

import cn.tolim.brainid.communal.data.app.entity.Connectors;
import cn.tolim.brainid.communal.data.app.mapper.ConnectorsMapper;
import cn.tolim.brainid.communal.data.app.service.ConnectorsService;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.springframework.stereotype.Repository;

@Repository
public class ConnectorsServiceImpl extends JpaServiceImpl<ConnectorsMapper, Connectors, String> implements ConnectorsService {

}
