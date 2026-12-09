package cn.tolim.brainid.communal.repository.account;

import cn.tolim.brainid.communal.entity.account.OrganizationMemberEntity;
import java.util.List;

public interface OrganizationMemberCustomizedRepository {

  void batchSave(List<OrganizationMemberEntity> list);
}
