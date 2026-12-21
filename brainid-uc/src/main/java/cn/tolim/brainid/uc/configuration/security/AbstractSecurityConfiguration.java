package cn.tolim.brainid.uc.configuration.security;

import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.core.security.configurer.DefaultSecurityConfigurers;
import cn.tolim.brainid.uc.authentication.AuthenticationTrustResolverImpl;
import cn.tolim.brainid.uc.authentication.UcAccessDeniedHandler;
import cn.tolim.brainid.uc.authentication.UcAuthenticationEntryPoint;
import cn.tolim.brainid.uc.authentication.UcSessionInformationExpiredStrategy;
import cn.tolim.brainid.support.web.useragent.UserAgentParser;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.ExceptionHandlingConfigurer;
import org.springframework.security.config.annotation.web.configurers.SessionManagementConfigurer;

public class AbstractSecurityConfiguration extends DefaultSecurityConfigurers {

  public AbstractSecurityConfiguration(
      UserAgentParser userAgentParser, SettingRepository settingRepository) {
    super(settingRepository);
    this.userAgentParser = userAgentParser;
  }

  public Customizer<SessionManagementConfigurer<HttpSecurity>>
      withSessionManagementConfigurerDefaults() {
    return withSessionManagementConfigurerDefaults(
        new UcSessionInformationExpiredStrategy());
  }

  public Customizer<ExceptionHandlingConfigurer<HttpSecurity>> withExceptionConfigurerDefaults() {
    return withExceptionConfigurerDefaults(
        new UcAuthenticationEntryPoint(userAgentParser),
        new UcAccessDeniedHandler(),
        new AuthenticationTrustResolverImpl());
  }

  private final UserAgentParser userAgentParser;
}
