package cn.tolim.brainid.auth.configuration;

import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_BASIC_DEFAULT_SETTINGS;
import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_BASIC_REMEMBER_ME_VALID_TIME;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.support.constant.BrainIdConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.RememberMeServices;
import org.springframework.security.web.authentication.rememberme.TokenBasedRememberMeServices;
import org.springframework.util.StringUtils;

@Configuration(proxyBeanMethods = false)
public class AuthRememberMeConfiguration {

  @Bean
  public RememberMeServices brainIdRememberMeServices(
      UserDetailsService userDetailsService,
      SettingRepository settingRepository,
      @Value("${brainid.auth.remember-me-key:${random.uuid}}") String rememberMeKey,
      @Value("${server.servlet.session.cookie.domain:}") String cookieDomain) {
    if (!StringUtils.hasText(rememberMeKey)) {
      rememberMeKey = UUID.randomUUID().toString();
    }
    SettingEntity setting = settingRepository.findByName(SECURITY_BASIC_REMEMBER_ME_VALID_TIME);
    String validitySeconds =
        setting == null
            ? SECURITY_BASIC_DEFAULT_SETTINGS.get(SECURITY_BASIC_REMEMBER_ME_VALID_TIME)
            : setting.getValue();
    TokenBasedRememberMeServices services =
        new TokenBasedRememberMeServices(rememberMeKey, userDetailsService);
    services.setTokenValiditySeconds(Integer.parseInt(validitySeconds));
    services.setAlwaysRemember(false);
    services.setCookieName(BrainIdConstants.REMEMBER_ME_COOKIE_NAME);
    services.setUseSecureCookie(true);
    if (StringUtils.hasText(cookieDomain)) {
      services.setCookieDomain(cookieDomain);
    }
    services.setCookieCustomizer(cookie -> cookie.setAttribute("SameSite", "Lax"));
    services.setAuthoritiesMapper(
        authorities -> {
          List<GrantedAuthority> mapped = new ArrayList<>(authorities);
          mapped.add(FactorGrantedAuthority.withFactor("remember_me").build());
          return mapped;
        });
    return services;
  }
}
