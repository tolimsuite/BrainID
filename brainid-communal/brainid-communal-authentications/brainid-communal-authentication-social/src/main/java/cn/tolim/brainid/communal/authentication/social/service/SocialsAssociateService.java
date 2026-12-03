package cn.tolim.brainid.communal.authentication.social.service;

import cn.tolim.brainid.communal.data.social.entity.SocialsAssociate;

import java.util.List;

public interface SocialsAssociateService {

    boolean insert(SocialsAssociate socialsAssociate);

    List<SocialsAssociate> query(SocialsAssociate socialsAssociate);

    SocialsAssociate get(SocialsAssociate socialsAssociate);

    boolean delete(SocialsAssociate socialsAssociate);

    boolean update(SocialsAssociate socialsAssociate);

    boolean associate(SocialsAssociate socialsAssociate);
}
