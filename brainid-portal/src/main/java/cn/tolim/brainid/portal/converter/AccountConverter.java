package cn.tolim.brainid.portal.converter;

import cn.tolim.brainid.authentication.core.IdentityProviderType;
import cn.tolim.brainid.communal.entity.account.UserDetailEntity;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.account.po.UserIdpBindPO;
import cn.tolim.brainid.communal.entity.authn.IdentityProviderEntity;
import cn.tolim.brainid.portal.pojo.request.UpdateUserInfoRequest;
import cn.tolim.brainid.portal.pojo.result.BoundIdpListResult;
import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import cn.tolim.brainid.support.util.HttpUrlUtils;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

@Component
public class AccountConverter {

  private final SupportProperties supportProperties;

  public AccountConverter(SupportProperties supportProperties) {
    this.supportProperties = supportProperties;
  }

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

  private String authPublicBaseUrl() {
    return StringUtils.removeEnd(
        HttpUrlUtils.format(supportProperties.getServer().getAuthPublicBaseUrl()), "/");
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
      String authBaseUrl = authPublicBaseUrl();
      result.setAuthorizationUri(
          authBaseUrl
              + IdentityProviderType.getIdentityProviderType(provider.getType())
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
