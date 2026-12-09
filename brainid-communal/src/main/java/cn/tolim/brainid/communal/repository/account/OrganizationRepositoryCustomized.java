package cn.tolim.brainid.communal.repository.account;

import cn.tolim.brainid.communal.entity.account.OrganizationEntity;
import cn.tolim.brainid.communal.entity.account.po.OrganizationPO;
import java.util.List;

public interface OrganizationRepositoryCustomized {

  void batchSave(List<OrganizationEntity> list);

  void batchUpdate(List<OrganizationEntity> list);

  List<OrganizationPO> getOrganizationList(String userId);
}
