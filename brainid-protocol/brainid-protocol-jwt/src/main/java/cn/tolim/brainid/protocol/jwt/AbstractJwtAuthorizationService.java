package cn.tolim.brainid.protocol.jwt;

import cn.tolim.brainid.application.core.AppAccount;
import cn.tolim.brainid.application.core.ApplicationServiceLoader;
import cn.tolim.brainid.application.jwt.JwtApplicationService;
import cn.tolim.brainid.protocol.core.LoginAccount;
import cn.tolim.brainid.protocol.jwt.client.JwtRegisteredClient;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import org.springframework.util.Assert;

public abstract class AbstractJwtAuthorizationService implements JwtAuthorizationService {
  private final ApplicationServiceLoader applicationServiceLoader;

  protected AbstractJwtAuthorizationService(ApplicationServiceLoader applicationServiceLoader) {
    Assert.notNull(applicationServiceLoader, "applicationServiceLoader must not be null");
    this.applicationServiceLoader = applicationServiceLoader;
  }

  @Override
  public Boolean hasLoginPermission(JwtRegisteredClient client, UserDetails user) {
    return null;
  }

  @Override
  public LoginAccount getDefaultLoginAccount(JwtRegisteredClient client, UserDetails user) {
    JwtApplicationService applicationService =
        (JwtApplicationService)
            applicationServiceLoader.getApplicationServiceByAppCode(client.getCode());
    AppAccount appAccount = applicationService.getDefaultAppAccount(client.getId(), user.getId());
    return LoginAccount.builder()
        .appId(appAccount.getAppId())
        .userId(appAccount.getUserId())
        .username(appAccount.getAccount())
        .password(appAccount.getPassword())
        .isDefault(appAccount.getDefaulted())
        .build();
  }
}
