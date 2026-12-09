package cn.tolim.brainid.communal.repository.identitysource;

import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEventRecordEntity;
import java.util.List;

public interface IdentitySourceEventRecordRepositoryCustomized {

  void batchSave(List<IdentitySourceEventRecordEntity> list);
}
