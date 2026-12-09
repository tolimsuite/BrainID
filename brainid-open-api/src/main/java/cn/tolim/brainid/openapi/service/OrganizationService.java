package cn.tolim.brainid.openapi.service;

import cn.tolim.brainid.openapi.pojo.result.OrganizationChildResult;
import cn.tolim.brainid.openapi.pojo.result.OrganizationResult;
import cn.tolim.brainid.openapi.pojo.save.OrganizationCreateParam;
import cn.tolim.brainid.openapi.pojo.update.OrganizationUpdateParam;
import java.util.List;

public interface OrganizationService {

  void createOrg(OrganizationCreateParam param);

  void updateOrg(OrganizationUpdateParam param);

  void updateStatus(String id, boolean enabled);

  void deleteOrg(String id);

  OrganizationResult getOrganizationById(String id);

  List<OrganizationChildResult> getChildOrganization(String parentId);

  String getOrganizationIdByExternalId(String externalId);
}
