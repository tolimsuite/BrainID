package cn.tolim.brainid.communal.data.authorization;

import java.util.List;

public interface ProjectGrantRepository {

    List<ProjectGrant> list(String instId, String appId, String orgId, int limit, int offset);

    long count(String instId, String appId, String orgId);

    ProjectGrant findById(String instId, String id);

    ProjectGrant insert(String instId, String appId, String orgId, String roleId,
                        String createdBy);

    boolean delete(String instId, String id);
}