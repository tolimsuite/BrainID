package cn.tolim.brainid.communal.data.synchronizer.service;

import cn.tolim.brainid.communal.data.synchronizer.entity.SynchroRelated;
import cn.tolim.brainid.communal.data.synchronizer.entity.Synchronizers;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;

import java.util.List;

public interface SynchroRelatedService extends IJpaService<SynchroRelated, String> {

    public int updateSyncTime(SynchroRelated synchroRelated);

    public List<SynchroRelated> findOrgs(Synchronizers synchronizer);

    public SynchroRelated findByOriginId(Synchronizers synchronizer, String originId, String classType);

    public void updateSynchroRelated(Synchronizers synchronizer, SynchroRelated synchroRelated, String classType);
}
