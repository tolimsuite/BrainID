package cn.tolim.brainid.communal.data.cnf.service.impl;

import cn.tolim.brainid.communal.data.cnf.entity.CnfSmsProvider;
import cn.tolim.brainid.communal.data.cnf.mapper.CnfSmsProviderMapper;
import cn.tolim.brainid.communal.data.cnf.service.CnfSmsProviderService;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.springframework.stereotype.Repository;


@Repository
public class CnfSmsProviderServiceImpl extends JpaServiceImpl<CnfSmsProviderMapper, CnfSmsProvider, String> implements CnfSmsProviderService {

}
