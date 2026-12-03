package cn.tolim.brainid.communal.data.authz.data;

import cn.tolim.brainid.communal.data.jpa.IJpaMapper;
import cn.tolim.brainid.communal.data.jpa.support.JpaEntityMetadata;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface DataPolicyMapper extends IJpaMapper<DataPolicy, String> {

    @Override
    default int insert(DataPolicy entity) {
        JpaEntityMetadata.of(DataPolicy.class).assignGeneratedId(entity);
        return insertDataPolicy(entity);
    }

    int insertDataPolicy(DataPolicy entity);

    int updateDataPolicy(DataPolicy entity);

    int deleteDataPolicy(@Param("id") String id, @Param("instId") String instId);

    DataPolicy findDataPolicy(@Param("id") String id, @Param("instId") String instId);

    List<DataPolicy> findByAppAndDataset(@Param("instId") String instId,
                                         @Param("appId") String appId,
                                         @Param("dataset") String dataset,
                                         @Param("status") Integer status);

    List<DataPolicy> findByApp(@Param("instId") String instId,
                               @Param("appId") String appId,
                               @Param("dataset") String dataset,
                               @Param("status") Integer status,
                               @Param("offset") int offset,
                               @Param("limit") int limit);

    long countByApp(@Param("instId") String instId,
                    @Param("appId") String appId,
                    @Param("dataset") String dataset,
                    @Param("status") Integer status);

    default List<DataPolicy> findActiveByAppAndDataset(String instId,
                                                       String appId,
                                                       String dataset) {
        return findByAppAndDataset(instId, appId, dataset, 1);
    }
}
