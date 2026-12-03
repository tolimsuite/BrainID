package cn.tolim.brainid.communal.data.authz.decision;

import java.util.List;

public interface EffectiveGrantQuery {

    List<EffectiveGrant> findEffectiveGrants(String instId, String appId, String userId);
}
