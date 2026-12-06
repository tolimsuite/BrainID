package cn.tolim.brainid.communal.data.authorization;

import java.util.List;

public interface PolicyAdapterRepository {

    List<PolicyAdapter> list(String instId, int limit, int offset);

    long count(String instId);

    PolicyAdapter findById(String instId, String id);

    PolicyAdapter insert(String instId, String name, String type, String tableName, int status,
                         String createdBy);

    boolean update(String instId, String id, String name, String type, String tableName,
                   int status);

    boolean delete(String instId, String id);
}