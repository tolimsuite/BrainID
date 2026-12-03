package cn.tolim.brainid.communal.data.authz.decision;

public interface ApplicationAccessService {

    ApplicationAccessResult check(String instId, String appId, String userId, boolean administrator);
}
