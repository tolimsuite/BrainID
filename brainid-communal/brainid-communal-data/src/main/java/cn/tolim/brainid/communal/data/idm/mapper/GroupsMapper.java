package cn.tolim.brainid.communal.data.idm.mapper;

import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;


public interface GroupsMapper extends IJpaMapper<Groups, String> {

    public List<Groups> queryDynamic(Groups groups);

    @Deprecated
    public List<Groups> queryByUserId(String userId);

    public List<Groups> queryByUserIdAndInstId(@Param("userId") String userId,
                                               @Param("instId") String instId);
}
