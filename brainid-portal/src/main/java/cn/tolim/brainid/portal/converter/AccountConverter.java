package cn.tolim.brainid.portal.converter;

import cn.tolim.brainid.authentication.core.IdentityProviderType;
import cn.tolim.brainid.communal.entity.account.UserDetailEntity;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.account.po.UserIdpBindPO;
import cn.tolim.brainid.communal.entity.authn.IdentityProviderEntity;
import cn.tolim.brainid.portal.pojo.request.UpdateUserInfoRequest;
import cn.tolim.brainid.portal.pojo.result.BoundIdpListResult;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class AccountConverter {

  public UserEntity toUserEntity(UpdateUserInfoRequest param) {
    UserEntity entity = new UserEntity();
    entity.setFullName(param.getFullName());
    entity.setNickName(param.getNickName());
    entity.setAvatar(param.getAvatar());
    return entity;
  }

  public UserDetailEntity toUserDetailEntity(UpdateUserInfoRequest param) {
    return new UserDetailEntity();
  }

  public List<BoundIdpListResult> toBoundIdpList(
      List<IdentityProviderEntity> identityProviderList, Iterable<UserIdpBindPO> userIdpBindList) {
    List<BoundIdpListResult> results = new ArrayList<>();
    for (IdentityProviderEntity provider : identityProviderList) {
      BoundIdpListResult result = new BoundIdpListResult();
      result.setIdpId(String.valueOf(provider.getId()));
      result.setCode(provider.getCode());
      result.setName(provider.getName());
      result.setType(provider.getType());
      result.setCategory(provider.getCategory());
      result.setAuthorizationUri(
          IdentityProviderType.getIdentityProviderType(provider.getType())
                  .getAuthorizationPathPrefix()
              + "/"
              + provider.getCode());
      result.setBound(false);
      for (UserIdpBindPO bind : userIdpBindList) {
        if (bind.getIdpId().equals(String.valueOf(provider.getId()))) {
          result.setBound(true);
          result.setId(bind.getId());
        }
      }
      results.add(result);
    }
    return results;
  }
}
