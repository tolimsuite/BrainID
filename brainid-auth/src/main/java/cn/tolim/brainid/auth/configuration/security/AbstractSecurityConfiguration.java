package cn.tolim.brainid.auth.configuration.security;

import static cn.tolim.brainid.support.security.constant.SecurityConstants.LOGOUT_PATH;

import cn.tolim.brainid.auth.authentication.SsoAccessDeniedHandler;
import cn.tolim.brainid.auth.authentication.SsoAuthenticationEntryPoint;
import cn.tolim.brainid.auth.authentication.SsoAuthenticationTrustResolver;
import cn.tolim.brainid.auth.authentication.SsoLogoutSuccessHandler;
import cn.tolim.brainid.auth.authentication.SsoSessionInformationExpiredStrategy;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.core.security.configurer.DefaultSecurityConfigurers;
import cn.tolim.brainid.support.web.useragent.UserAgentParser;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.ExceptionHandlingConfigurer;
import org.springframework.security.config.annotation.web.configurers.LogoutConfigurer;
import org.springframework.security.config.annotation.web.configurers.SessionManagementConfigurer;

public class AbstractSecurityConfiguration extends DefaultSecurityConfigurers {

  public AbstractSecurityConfiguration(
      UserAgentParser userAgentParser, SettingRepository settingRepository) {
    super(settingRepository);
    this.userAgentParser = userAgentParser;
  }

  public Customizer<SessionManagementConfigurer<HttpSecurity>>
      withSessionManagementConfigurerDefaults() {
    return withSessionManagementConfigurerDefaults(new SsoSessionInformationExpiredStrategy());
  }

  public Customizer<LogoutConfigurer<HttpSecurity>> withLogoutConfigurerDefaults() {
    return configurer -> {
      configurer.logoutUrl(LOGOUT_PATH);
      configurer.logoutSuccessHandler(new SsoLogoutSuccessHandler());
      configurer.permitAll();
    };
  }

  public Customizer<ExceptionHandlingConfigurer<HttpSecurity>> withExceptionConfigurerDefaults() {
    return withExceptionConfigurerDefaults(
        new SsoAuthenticationEntryPoint(userAgentParser),
        new SsoAccessDeniedHandler(),
        new SsoAuthenticationTrustResolver());
  }

  private final UserAgentParser userAgentParser;
}
