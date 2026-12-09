package cn.tolim.brainid.protocol.form;

import cn.tolim.brainid.application.core.AppAccount;
import cn.tolim.brainid.application.core.ApplicationServiceLoader;
import cn.tolim.brainid.application.form.FormApplicationService;
import cn.tolim.brainid.protocol.core.LoginAccount;
import cn.tolim.brainid.protocol.form.client.FormRegisteredClient;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import org.springframework.util.Assert;

public abstract class AbstractFormAuthorizationService implements FormAuthorizationService {

  private final ApplicationServiceLoader applicationServiceLoader;

  protected AbstractFormAuthorizationService(ApplicationServiceLoader applicationServiceLoader) {
    Assert.notNull(applicationServiceLoader, "applicationServiceLoader cannot be null");
    this.applicationServiceLoader = applicationServiceLoader;
  }

  @Override
  public Boolean hasLoginPermission(FormRegisteredClient client, UserDetails user) {
    return null;
  }

  @Override
  public LoginAccount getDefaultLoginAccount(FormRegisteredClient client, UserDetails user) {
    FormApplicationService applicationService =
        (FormApplicationService)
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
