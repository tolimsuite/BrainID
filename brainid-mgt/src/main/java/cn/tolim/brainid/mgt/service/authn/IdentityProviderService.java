package cn.tolim.brainid.mgt.service.authn;

import cn.tolim.brainid.communal.entity.authn.IdentityProviderEntity;
import cn.tolim.brainid.mgt.pojo.query.authn.IdentityProviderListQuery;
import cn.tolim.brainid.mgt.pojo.result.authn.IdentityProviderCreateResult;
import cn.tolim.brainid.mgt.pojo.result.authn.IdentityProviderListResult;
import cn.tolim.brainid.mgt.pojo.result.authn.IdentityProviderResult;
import cn.tolim.brainid.mgt.pojo.save.authn.IdentityProviderCreateParam;
import cn.tolim.brainid.mgt.pojo.update.authn.IdpUpdateParam;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import java.util.List;

public interface IdentityProviderService {

  Boolean identityProviderIsEnable(String id);

  List<IdentityProviderEntity> getByIdentityProvider(String provider);

  Page<IdentityProviderListResult> getIdentityProviderList(
      PageModel pageModel, IdentityProviderListQuery query);

  IdentityProviderResult getIdentityProvider(String id);

  IdentityProviderCreateResult createIdp(IdentityProviderCreateParam param);

  Boolean updateIdentityProviderStatus(String id, Boolean enabled);

  Boolean updateIdentityProvider(IdpUpdateParam param);

  Boolean deleteIdentityProvider(String id);
}
