package cn.tolim.brainid.communal.data.cnf.service.impl;


import cn.tolim.brainid.communal.data.cnf.entity.CnfEmailSenders;
import cn.tolim.brainid.communal.data.cnf.mapper.CnfEmailSendersMapper;
import cn.tolim.brainid.communal.data.cnf.service.CnfEmailSendersService;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.springframework.stereotype.Repository;


@Repository
public class CnfEmailSendersServiceImpl extends JpaServiceImpl<CnfEmailSendersMapper, CnfEmailSenders, String> implements CnfEmailSendersService {

}
