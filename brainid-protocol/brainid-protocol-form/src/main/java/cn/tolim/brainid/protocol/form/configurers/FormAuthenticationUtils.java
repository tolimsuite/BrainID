package cn.tolim.brainid.protocol.form.configurers;

import cn.tolim.brainid.application.core.ApplicationServiceLoader;
import cn.tolim.brainid.protocol.core.configurer.AuthenticationUtils;
import cn.tolim.brainid.protocol.form.FormAuthorizationService;
import cn.tolim.brainid.protocol.form.InMemoryFormAuthorizationService;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;

public class FormAuthenticationUtils {

  public static FormAuthorizationService getAuthorizationService(HttpSecurity httpSecurity) {
    FormAuthorizationService authorizationService =
        httpSecurity.getSharedObject(FormAuthorizationService.class);
    if (authorizationService == null) {
      authorizationService =
          AuthenticationUtils.getOptionalBean(httpSecurity, FormAuthorizationService.class);
      if (authorizationService == null) {
        ApplicationServiceLoader applicationServiceLoader =
            AuthenticationUtils.getOptionalBean(httpSecurity, ApplicationServiceLoader.class);
        authorizationService = new InMemoryFormAuthorizationService(applicationServiceLoader);
      }
      httpSecurity.setSharedObject(FormAuthorizationService.class, authorizationService);
    }
    return authorizationService;
  }
}
