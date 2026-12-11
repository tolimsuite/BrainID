package cn.tolim.brainid.auth.service;

import cn.tolim.brainid.auth.converter.LoginConfigConverter;
import cn.tolim.brainid.auth.pojo.result.IdentityProviderResult;
import cn.tolim.brainid.auth.pojo.result.LoginConfigResult;
import cn.tolim.brainid.communal.entity.authn.IdentityProviderEntity;
import cn.tolim.brainid.communal.repository.authentication.IdentityProviderRepository;
import java.util.List;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@AllArgsConstructor
public class LoginConfigServiceImpl implements LoginConfigService {

  @Override
  public LoginConfigResult getLoginConfig() {
    List<IdentityProviderEntity> list =
        identityProviderRepository.findByEnabledIsTrueAndDisplayedIsTrue();
    List<IdentityProviderResult> idps = loginConfigConverter.toLoginConfigList(list);
    return LoginConfigResult.builder().idps(idps).build();
  }

  private final LoginConfigConverter loginConfigConverter;

  private final IdentityProviderRepository identityProviderRepository;
}
