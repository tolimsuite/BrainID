package cn.tolim.brainid.communal.data.social.mapper;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.social.entity.SocialsAssociate;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;

import java.util.List;

public interface SocialsAssociateMapper extends IJpaMapper<SocialsAssociate, String> {

    public List<SocialsAssociate> queryByUser(UserInfo user);
}
