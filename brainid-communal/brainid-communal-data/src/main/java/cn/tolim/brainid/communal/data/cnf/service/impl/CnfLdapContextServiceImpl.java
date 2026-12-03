package cn.tolim.brainid.communal.data.cnf.service.impl;

import cn.tolim.brainid.communal.data.cnf.entity.CnfLdapContext;
import cn.tolim.brainid.communal.data.cnf.mapper.CnfLdapContextMapper;
import cn.tolim.brainid.communal.data.cnf.service.CnfLdapContextService;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.springframework.stereotype.Repository;


@Repository
public class CnfLdapContextServiceImpl extends JpaServiceImpl<CnfLdapContextMapper, CnfLdapContext, String> implements CnfLdapContextService {

}
