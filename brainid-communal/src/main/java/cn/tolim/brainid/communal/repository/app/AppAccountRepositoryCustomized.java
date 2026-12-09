package cn.tolim.brainid.communal.repository.app;

import cn.tolim.brainid.communal.entity.app.po.AppAccountPO;
import cn.tolim.brainid.communal.entity.app.query.AppAccountQueryParam;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AppAccountRepositoryCustomized {

  Page<AppAccountPO> getAppAccountList(AppAccountQueryParam query, Pageable pageable);
}
