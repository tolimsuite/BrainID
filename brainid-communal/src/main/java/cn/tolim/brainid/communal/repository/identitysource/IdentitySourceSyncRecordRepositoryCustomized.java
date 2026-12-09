package cn.tolim.brainid.communal.repository.identitysource;

import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceSyncRecordEntity;
import java.util.List;

public interface IdentitySourceSyncRecordRepositoryCustomized {

  void batchSave(List<IdentitySourceSyncRecordEntity> list);
}
