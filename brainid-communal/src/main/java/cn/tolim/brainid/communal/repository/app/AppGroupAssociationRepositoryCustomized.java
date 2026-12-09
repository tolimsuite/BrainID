package cn.tolim.brainid.communal.repository.app;

import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.entity.app.query.AppGroupAssociationListQueryParam;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AppGroupAssociationRepositoryCustomized {

  Page<AppEntity> getAppGroupAssociationList(
      AppGroupAssociationListQueryParam query, Pageable pageable);
}
