package cn.tolim.brainid.support.security.util;

import cn.tolim.brainid.support.i18n.Messages;
import java.util.Map;
import org.springframework.beans.factory.BeanFactoryUtils;
import org.springframework.beans.factory.NoUniqueBeanDefinitionException;
import org.springframework.context.ApplicationContext;
import org.springframework.core.ResolvableType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

public final class HttpSecurityConfigUtils {

  private HttpSecurityConfigUtils() {}

  public static UserDetailsService getUserDetailsService(HttpSecurity http) {
    UserDetailsService userDetailsService = http.getSharedObject(UserDetailsService.class);
    if (userDetailsService == null) {
      ApplicationContext applicationContext = http.getSharedObject(ApplicationContext.class);
      if (applicationContext == null) {
        throw new IllegalStateException(
            Messages.get("error.support.security.application_context_unavailable"));
      }
      userDetailsService = applicationContext.getBean(UserDetailsService.class);
      http.setSharedObject(UserDetailsService.class, userDetailsService);
    }
    return userDetailsService;
  }

  public static <T> T getOptionalBean(HttpSecurity http, Class<T> type) {
    ApplicationContext applicationContext = http.getSharedObject(ApplicationContext.class);
    if (applicationContext == null) {
      return null;
    }
    Map<String, T> beans = BeanFactoryUtils.beansOfTypeIncludingAncestors(applicationContext, type);
    if (beans.size() > 1) {
      throw new NoUniqueBeanDefinitionException(type, beans.keySet());
    }
    return beans.isEmpty() ? null : beans.values().iterator().next();
  }

  @SuppressWarnings("unchecked")
  public static <T> T getOptionalBean(HttpSecurity http, ResolvableType type) {
    ApplicationContext applicationContext = http.getSharedObject(ApplicationContext.class);
    if (applicationContext == null) {
      return null;
    }
    String[] beanNames =
        BeanFactoryUtils.beanNamesForTypeIncludingAncestors(applicationContext, type);
    if (beanNames.length > 1) {
      throw new NoUniqueBeanDefinitionException(type, beanNames);
    }
    return beanNames.length == 0 ? null : (T) applicationContext.getBean(beanNames[0]);
  }

  public static PasswordEncoder getPasswordEncoder(HttpSecurity http) {
    PasswordEncoder passwordEncoder = http.getSharedObject(PasswordEncoder.class);
    if (passwordEncoder == null) {
      passwordEncoder = getOptionalBean(http, PasswordEncoder.class);
      if (passwordEncoder == null) {
        throw new IllegalStateException(
            Messages.get("error.support.security.password_encoder_unavailable"));
      }
      http.setSharedObject(PasswordEncoder.class, passwordEncoder);
    }
    return passwordEncoder;
  }
}
