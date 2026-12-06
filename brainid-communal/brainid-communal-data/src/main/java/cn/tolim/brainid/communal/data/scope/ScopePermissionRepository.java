package cn.tolim.brainid.communal.data.scope;

import java.util.Collection;
import java.util.List;

public interface ScopePermissionRepository {

    List<ScopePermission> list(String instId, String appId, String scope, int limit, int offset);

    long count(String instId, String appId, String scope);

    ScopePermission findById(String instId, String id);

    List<ScopePermission> findByAppAndScopes(String instId, String appId, Collection<String> scopes);

    ScopePermission insert(String instId, String appId, String scope, String resourceId,
                           String permissionCode, String createdBy);

    int deleteByAppAndScope(String instId, String appId, String scope);

    boolean delete(String instId, String id);
}