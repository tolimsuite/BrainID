package cn.tolim.brainid.communal.repository.app;

import cn.tolim.brainid.communal.entity.app.po.AppAccessPolicyPO;
import cn.tolim.brainid.communal.entity.app.query.AppAccessPolicyQueryParam;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AppAccessPolicyRepositoryCustomized {

  Page<AppAccessPolicyPO> getAppPolicyList(AppAccessPolicyQueryParam query, Pageable pageable);
}
