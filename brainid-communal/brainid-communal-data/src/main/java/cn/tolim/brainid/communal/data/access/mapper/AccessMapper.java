package cn.tolim.brainid.communal.data.access.mapper;

import cn.tolim.brainid.communal.data.access.entity.Access;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface AccessMapper extends IJpaMapper<Access, String> {

    List<Access> appsInGroup(Access entity);

    List<Access> appsNotInGroup(Access entity);

    int deleteAccess(@Param("id") String id, @Param("instId") String instId);
}