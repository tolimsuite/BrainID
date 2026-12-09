package cn.tolim.brainid.mgt.service.account;

import cn.tolim.brainid.communal.entity.account.OrganizationEntity;
import cn.tolim.brainid.mgt.pojo.result.account.*;
import cn.tolim.brainid.mgt.pojo.save.account.OrganizationCreateParam;
import cn.tolim.brainid.mgt.pojo.update.account.OrganizationUpdateParam;
import java.util.List;

public interface OrganizationService {

  Boolean createOrg(OrganizationCreateParam param);

  Boolean updateOrg(OrganizationUpdateParam param);

  Boolean updateStatus(String id, boolean enabled);

  Boolean deleteOrg(String id);

  OrganizationResult getOrganization(String id);

  Boolean moveOrganization(String id, String parentId);

  OrganizationRootResult getRootOrganization();

  List<OrganizationChildResult> getChildOrganization(String parentId);

  List<OrganizationEntity> getChildOrgList(
      String parentId, String dataOrigin, String identitySourceId);

  List<SearchOrganizationTreeResult> searchOrganizationTree(String keyWord);

  List<SearchOrganizationResult> searchOrganization(String keyWord);

  OrganizationEntity getById(String id);

  OrganizationEntity getOrganizationByExternalId(String id, String identitySourceId);

  List<BatchOrganizationResult> batchGetOrganization(List<String> ids);
}
