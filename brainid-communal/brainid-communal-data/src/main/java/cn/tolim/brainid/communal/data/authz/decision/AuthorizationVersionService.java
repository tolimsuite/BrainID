package cn.tolim.brainid.communal.data.authz.decision;

public interface AuthorizationVersionService {

    AuthorizationVersion read(String instId, String appId);

    AuthorizationVersion bumpTenant(String instId);

    AuthorizationVersion bumpApp(String instId, String appId);

    AuthorizationVersion bumpAll(String instId, String appId);
}
