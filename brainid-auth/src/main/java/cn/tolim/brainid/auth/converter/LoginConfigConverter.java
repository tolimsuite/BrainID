package cn.tolim.brainid.auth.converter;

import cn.tolim.brainid.auth.pojo.result.IdentityProviderResult;
import cn.tolim.brainid.authentication.core.IdentityProviderType;
import cn.tolim.brainid.communal.entity.authn.IdentityProviderEntity;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class LoginConfigConverter {

  public List<IdentityProviderResult> toLoginConfigList(List<IdentityProviderEntity> entities) {
    List<IdentityProviderResult> results = new ArrayList<>();
    for (IdentityProviderEntity entity : entities) {
      IdentityProviderResult result = new IdentityProviderResult();
      result.setCode(entity.getCode());
      result.setName(entity.getName());
      result.setType(entity.getType());
      result.setCategory(entity.getCategory());
      result.setAuthorizationUri(
          IdentityProviderType.getIdentityProviderType(entity.getType())
                  .getAuthorizationPathPrefix()
              + "/"
              + entity.getCode());
      results.add(result);
    }
    return results;
  }
}
