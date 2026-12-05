package cn.tolim.brainid.communal.data.authorization;

import java.util.List;

public interface UserGrantRepository {

    List<UserGrant> list(String instId, String userId, String appId, int limit, int offset);

    long count(String instId, String userId, String appId);

    UserGrant findById(String instId, String id);

    UserGrant insert(String instId, String userId, String appId, String orgId,
                     String roleId, String createdBy);

    boolean delete(String instId, String id);
}