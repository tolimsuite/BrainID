package cn.tolim.brainid.communal.data.synchronizer.service.impl;

import cn.tolim.brainid.communal.data.synchronizer.entity.Synchronizers;
import cn.tolim.brainid.communal.data.synchronizer.mapper.SynchronizersMapper;
import cn.tolim.brainid.communal.data.synchronizer.service.SynchronizersService;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

@Repository("synchronizersService")
public class SynchronizersServiceImpl extends JpaServiceImpl<SynchronizersMapper, Synchronizers, String> implements SynchronizersService {
    static final Logger _logger = LoggerFactory.getLogger(SynchronizersServiceImpl.class);

}
