package cn.tolim.brainid.support.security.util;

import org.springframework.context.ApplicationContext;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;

public final class HttpSecurityConfigUtils {

  private HttpSecurityConfigUtils() {}

  public static UserDetailsService getUserDetailsService(HttpSecurity http) {
    UserDetailsService userDetailsService = http.getSharedObject(UserDetailsService.class);
    if (userDetailsService == null) {
      ApplicationContext applicationContext = http.getSharedObject(ApplicationContext.class);
      if (applicationContext == null) {
        throw new IllegalStateException("ApplicationContext is not available");
      }
      userDetailsService = applicationContext.getBean(UserDetailsService.class);
      http.setSharedObject(UserDetailsService.class, userDetailsService);
    }
    return userDetailsService;
  }
}
