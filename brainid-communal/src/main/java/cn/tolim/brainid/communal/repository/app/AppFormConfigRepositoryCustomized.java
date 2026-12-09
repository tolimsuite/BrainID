package cn.tolim.brainid.communal.repository.app;

import cn.tolim.brainid.communal.entity.app.po.AppFormConfigPO;

public interface AppFormConfigRepositoryCustomized {

  AppFormConfigPO getByAppId(Long appId);

  AppFormConfigPO getByClientId(String clientId);

  AppFormConfigPO findByAppCode(String appCode);
}
