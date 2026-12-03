package cn.tolim.brainid.communal.data.synchronizer.mapper;

import cn.tolim.brainid.communal.data.synchronizer.entity.SynchroAssociation;
import org.apache.ibatis.annotations.Param;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;

import java.util.List;


public interface SynchroAssociationMapper extends IJpaMapper<SynchroAssociation, String> {
    public List<SynchroAssociation> findBySyncIdAndObjectType(@Param("syncId") Long jobId, @Param("objectType") String objectType);

    public List<SynchroAssociation> findBySyncId(Long syncId);


    void deleteFieldMapById(Long id);

    void deleteFiledMapBySyncId(Long syncId);

    void deleteBySyncIdAndObjectType(@Param("syncId") Long syncId, @Param("objectType") String objectType);
}
