package cn.tolim.brainid.communal.data.access.mapper;

import cn.tolim.brainid.communal.data.access.entity.Access;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;


public interface AccessMapper extends IJpaMapper<Access, String> {

    public List<Access> appsInGroup(Access entity);


    public List<Access> appsNotInGroup(Access entity);

    Access findById(@Param("id") String id, @Param("instId") String instId);

    List<Access> findByApp(@Param("instId") String instId,
                           @Param("appId") String appId,
                           @Param("status") Integer status);

    default List<Access> findActiveByApp(String instId, String appId) {
        return findByApp(instId, appId, 1);
    }

    List<Access> findBySubject(@Param("instId") String instId,
                               @Param("appId") String appId,
                               @Param("subjectType") String subjectType,
                               @Param("subjectId") String subjectId,
                               @Param("status") Integer status);

    default List<Access> findActiveBySubject(String instId,
                                             String appId,
                                             String subjectType,
                                             String subjectId) {
        return findBySubject(instId, appId, subjectType, subjectId, 1);
    }

    int updateAccess(Access entity);

    int deleteAccess(@Param("id") String id, @Param("instId") String instId);
}
