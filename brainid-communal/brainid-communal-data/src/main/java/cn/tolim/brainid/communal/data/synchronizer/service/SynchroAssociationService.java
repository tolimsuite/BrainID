package cn.tolim.brainid.communal.data.synchronizer.service;

import cn.tolim.brainid.communal.data.synchronizer.entity.SynchroAssociation;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;

import java.util.List;

public interface SynchroAssociationService extends IJpaService<SynchroAssociation, String> {

    public List<SynchroAssociation> findBySyncIdAndObjectType(Long syncId, String objectType);

    public void deleteFieldMapById(Long id);

    public List<SynchroAssociation> findBySyncId(Long syncId);

    public List<SynchroAssociation> findBySyncId(Long syncId, String instId);

}
