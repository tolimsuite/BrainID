package cn.tolim.brainid.communal.data.social.service.impl;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.social.entity.SocialsAssociate;
import cn.tolim.brainid.communal.data.social.mapper.SocialsAssociateMapper;
import cn.tolim.brainid.communal.data.social.service.SocialsAssociatesService;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.springframework.stereotype.Repository;

import java.util.List;


@Repository
public class SocialsAssociatesServiceImpl extends JpaServiceImpl<SocialsAssociateMapper, SocialsAssociate, String> implements SocialsAssociatesService {

    @Override
    public List<SocialsAssociate> queryByUser(UserInfo user) {
        return getMapper().queryByUser(user);
    }

}
