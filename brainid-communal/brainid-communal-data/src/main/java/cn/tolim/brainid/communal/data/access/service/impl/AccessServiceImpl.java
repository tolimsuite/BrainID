package cn.tolim.brainid.communal.data.access.service.impl;

import cn.tolim.brainid.communal.data.access.entity.Access;
import cn.tolim.brainid.communal.data.access.mapper.AccessMapper;
import cn.tolim.brainid.communal.data.access.service.AccessService;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.springframework.stereotype.Repository;

@Repository
public class AccessServiceImpl extends JpaServiceImpl<AccessMapper, Access, String> implements AccessService {

}
