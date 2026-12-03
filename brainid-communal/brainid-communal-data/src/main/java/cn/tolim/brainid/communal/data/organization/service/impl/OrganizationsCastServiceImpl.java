package cn.tolim.brainid.communal.data.organization.service.impl;

import cn.tolim.brainid.communal.data.organization.entity.OrganizationsCast;
import cn.tolim.brainid.communal.data.organization.mapper.OrganizationsCastMapper;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsCastService;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;


@Repository
public class OrganizationsCastServiceImpl extends JpaServiceImpl<OrganizationsCastMapper, OrganizationsCast, String> implements OrganizationsCastService {
    static final Logger _logger = LoggerFactory.getLogger(OrganizationsCastServiceImpl.class);

}
