package cn.tolim.brainid.communal.data.synchronizer.service.impl;

import cn.tolim.brainid.communal.core.util.date.DateUtils;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.synchronizer.entity.SynchroRelated;
import cn.tolim.brainid.communal.data.synchronizer.entity.Synchronizers;
import cn.tolim.brainid.communal.data.synchronizer.mapper.SynchroRelatedMapper;
import cn.tolim.brainid.communal.data.synchronizer.service.SynchroRelatedService;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.springframework.stereotype.Repository;

import java.sql.Types;
import java.util.Date;
import java.util.List;

@Repository
public class SynchroRelatedServiceImpl extends JpaServiceImpl<SynchroRelatedMapper, SynchroRelated, String> implements SynchroRelatedService {

    @Override
    public int updateSyncTime(SynchroRelated synchroRelated) {
        return getMapper().updateSyncTime(synchroRelated);
    }

    @Override
    public List<SynchroRelated> findOrgs(Synchronizers synchronizer) {
        return find(
                "instid = ? and syncid = ? and objecttype = ? ",
                new Object[]{synchronizer.getInstId(), synchronizer.getId(), Organizations.CLASS_TYPE},
                new int[]{Types.VARCHAR, Types.VARCHAR, Types.VARCHAR}
        );
    }

    @Override
    public SynchroRelated findByOriginId(Synchronizers synchronizer, String originId, String classType) {
        return findOne("instid = ? and syncId = ? and originid = ? and objecttype = ? ",
                new Object[]{synchronizer.getInstId(), synchronizer.getId(), originId, classType},
                new int[]{Types.VARCHAR, Types.VARCHAR, Types.VARCHAR, Types.VARCHAR});
    }

    @Override
    public void updateSynchroRelated(Synchronizers synchronizer, SynchroRelated synchroRelated, String classType) {
        SynchroRelated loadSynchroRelated =
                findByOriginId(
                        synchronizer, synchroRelated.getOriginId(), classType);
        if (loadSynchroRelated == null) {
            insert(synchroRelated);
        } else {
            synchroRelated.setId(loadSynchroRelated.getId());
            synchroRelated.setSyncTime(DateUtils.formatDateTime(new Date()));
            updateSyncTime(synchroRelated);
        }
    }
}
