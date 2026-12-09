package cn.tolim.brainid.mgt.service.identitysource;

import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEntity;
import cn.tolim.brainid.mgt.pojo.other.IdentitySourceConfigValidatorParam;
import cn.tolim.brainid.mgt.pojo.query.identity.IdentitySourceListQuery;
import cn.tolim.brainid.mgt.pojo.result.identitysource.IdentitySourceListResult;
import cn.tolim.brainid.mgt.pojo.save.identitysource.IdentitySourceConfigSaveParam;
import cn.tolim.brainid.mgt.pojo.save.identitysource.IdentitySourceCreateParam;
import cn.tolim.brainid.mgt.pojo.save.identitysource.IdentitySourceCreateResult;
import cn.tolim.brainid.mgt.pojo.update.identity.IdentitySourceUpdateParam;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;

public interface IdentitySourceService {

  Page<IdentitySourceListResult> getIdentitySourceList(
      IdentitySourceListQuery query, PageModel pageModel);

  IdentitySourceEntity getIdentitySource(String id);

  IdentitySourceCreateResult createIdentitySource(IdentitySourceCreateParam param);

  Boolean updateIdentitySource(IdentitySourceUpdateParam param);

  Boolean disableIdentitySource(String id);

  Boolean enableIdentitySource(String id);

  Boolean deleteIdentitySource(String id);

  Boolean saveIdentitySourceConfig(IdentitySourceConfigSaveParam param);

  void updateStrategyConfig(String id, String strategyConfig);

  Boolean identitySourceConfigValidator(IdentitySourceConfigValidatorParam param);
}
