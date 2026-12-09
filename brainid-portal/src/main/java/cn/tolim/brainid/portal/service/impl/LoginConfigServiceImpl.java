package cn.tolim.brainid.portal.service.impl;

import cn.tolim.brainid.communal.entity.authn.IdentityProviderEntity;
import cn.tolim.brainid.communal.repository.authentication.IdentityProviderRepository;
import cn.tolim.brainid.portal.converter.LoginConfigConverter;
import cn.tolim.brainid.portal.pojo.result.IdentityProviderResult;
import cn.tolim.brainid.portal.pojo.result.LoginConfigResult;
import cn.tolim.brainid.portal.service.LoginConfigService;
import java.util.List;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@AllArgsConstructor
public class LoginConfigServiceImpl implements LoginConfigService {

  @Override
  public LoginConfigResult getLoginConfig() {
    LoginConfigResult.LoginConfigResultBuilder builder = LoginConfigResult.builder();

    List<IdentityProviderEntity> list =
        identityProviderRepository.findByEnabledIsTrueAndDisplayedIsTrue();
    List<IdentityProviderResult> idps = loginConfigConverter.toLoginConfigList(list);
    builder.idps(idps);
    return builder.build();
  }

  private final LoginConfigConverter loginConfigConverter;

  private final IdentityProviderRepository identityProviderRepository;
}
