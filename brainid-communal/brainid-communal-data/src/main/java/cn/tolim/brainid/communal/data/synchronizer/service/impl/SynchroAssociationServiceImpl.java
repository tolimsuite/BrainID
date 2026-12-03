package cn.tolim.brainid.communal.data.synchronizer.service.impl;

import cn.tolim.brainid.communal.data.synchronizer.entity.SynchroAssociation;
import cn.tolim.brainid.communal.data.synchronizer.mapper.SynchroAssociationMapper;
import cn.tolim.brainid.communal.data.synchronizer.service.SynchroAssociationService;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.springframework.stereotype.Repository;

import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

@Repository
public class SynchroAssociationServiceImpl extends JpaServiceImpl<SynchroAssociationMapper, SynchroAssociation, String> implements SynchroAssociationService {

    @Override
    public List<SynchroAssociation> findBySyncIdAndObjectType(Long syncId, String objectType) {

        return getMapper().findBySyncIdAndObjectType(syncId, objectType);
    }

    @Override
    public void deleteFieldMapById(Long id) {
        ArrayList<String> ids = new ArrayList<>();
        ids.add(String.valueOf(id));
        super.deleteBatch(ids);
    }

    @Override
    public List<SynchroAssociation> findBySyncId(Long syncId) {
        List<SynchroAssociation> list = find(" syncId = ? ",
                new Object[]{syncId},
                new int[]{Types.BIGINT});
        return list;

    }

    @Override
    public List<SynchroAssociation> findBySyncId(Long syncId, String instId) {
        List<SynchroAssociation> list = find(" syncId = ? and instId = ? ",
                new Object[]{syncId, instId},
                new int[]{Types.BIGINT, Types.VARCHAR});
        return list;

    }


}
