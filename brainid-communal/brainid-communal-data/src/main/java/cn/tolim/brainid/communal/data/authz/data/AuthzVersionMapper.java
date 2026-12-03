package cn.tolim.brainid.communal.data.authz.data;

import cn.tolim.brainid.communal.data.jpa.IJpaMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface AuthzVersionMapper extends IJpaMapper<AuthzVersion, String> {

    String SCOPE_TENANT = "TENANT";
    String SCOPE_APP = "APP";

    @Override
    default int insert(AuthzVersion entity) {
        return insertVersion(entity);
    }

    int insertVersion(AuthzVersion entity);

    AuthzVersion findVersion(@Param("instId") String instId,
                             @Param("scope") String scope,
                             @Param("scopeId") String scopeId);

    List<AuthzVersion> findVersions(@Param("instId") String instId,
                                    @Param("appId") String appId);

    long bumpVersion(@Param("instId") String instId,
                     @Param("scope") String scope,
                     @Param("scopeId") String scopeId);

    int deleteVersion(@Param("instId") String instId,
                      @Param("scope") String scope,
                      @Param("scopeId") String scopeId);

    default AuthzVersion findTenantVersion(String instId) {
        return findVersion(instId, SCOPE_TENANT, instId);
    }

    default AuthzVersion findAppVersion(String instId, String appId) {
        return findVersion(instId, SCOPE_APP, appId);
    }

    default long bumpTenant(String instId) {
        return bumpVersion(instId, SCOPE_TENANT, instId);
    }

    default long bumpApp(String instId, String appId) {
        return bumpVersion(instId, SCOPE_APP, appId);
    }
}
