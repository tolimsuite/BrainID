package cn.tolim.brainid.communal.data.social.service;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.social.entity.SocialsAssociate;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;

import java.util.List;


public interface SocialsAssociatesService extends IJpaService<SocialsAssociate, String> {

    public List<SocialsAssociate> queryByUser(UserInfo user);

}
