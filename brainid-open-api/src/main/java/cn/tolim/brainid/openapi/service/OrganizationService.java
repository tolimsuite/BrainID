package cn.tolim.brainid.openapi.service;

import cn.tolim.brainid.openapi.pojo.result.OrganizationChildResult;
import cn.tolim.brainid.openapi.pojo.result.OrganizationResult;
import cn.tolim.brainid.openapi.pojo.save.OrganizationCreateParam;
import cn.tolim.brainid.openapi.pojo.update.OrganizationUpdateParam;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;

public interface OrganizationService {

  void createOrg(OrganizationCreateParam param);

  void updateOrg(OrganizationUpdateParam param);

  void updateStatus(String id, boolean enabled);

  void deleteOrg(String id);

  OrganizationResult getOrganizationById(String id);

  Page<OrganizationChildResult> getChildOrganization(String parentId, PageModel pageModel);

  String getOrganizationIdByExternalId(String externalId);
}
