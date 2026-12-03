package cn.tolim.brainid.communal.data.synchronizer.mapper;

import cn.tolim.brainid.communal.data.synchronizer.entity.SynchroRelated;
import org.apache.ibatis.annotations.Update;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;

public interface SynchroRelatedMapper extends IJpaMapper<SynchroRelated, String> {
    @Update("update brainid_synchro_related set synctime = #{syncTime} where id= #{id} ")
    public int updateSyncTime(SynchroRelated synchroRelated);
}
