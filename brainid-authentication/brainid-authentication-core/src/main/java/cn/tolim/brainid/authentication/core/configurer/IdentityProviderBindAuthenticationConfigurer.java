package cn.tolim.brainid.authentication.core.configurer;

import static cn.tolim.brainid.authentication.core.filter.IdentityProviderBindUserAuthenticationFilter.DEFAULT_FILTER_PROCESSES_URI;
import static cn.tolim.brainid.support.security.util.HttpSecurityConfigUtils.getUserDetailsService;
import static cn.tolim.brainid.support.security.util.HttpSecurityFilterOrderRegistrationUtils.putFilterBefore;

import cn.tolim.brainid.authentication.core.IdentityProviderAuthenticationService;
import cn.tolim.brainid.authentication.core.authentication.IdentityProviderAuthenticationProvider;
import cn.tolim.brainid.authentication.core.filter.IdentityProviderBindUserAuthenticationFilter;
import java.util.Objects;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractAuthenticationFilterConfigurer;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.web.OAuth2LoginAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.Assert;

public class IdentityProviderBindAuthenticationConfigurer
    extends AbstractAuthenticationFilterConfigurer<
        HttpSecurity,
        IdentityProviderBindAuthenticationConfigurer,
        IdentityProviderBindUserAuthenticationFilter> {

  private UserDetailsService userDetailsService;

  private final IdentityProviderAuthenticationService identityProviderAuthenticationService;

  private final PasswordEncoder passwordEncoder;

  public IdentityProviderBindAuthenticationConfigurer(
      UserDetailsService userDetailsService,
      IdentityProviderAuthenticationService identityProviderAuthenticationService,
      PasswordEncoder passwordEncoder) {
    super(new IdentityProviderBindUserAuthenticationFilter(), DEFAULT_FILTER_PROCESSES_URI);
    Assert.notNull(userDetailsService, "userDetailsService must not be null");
    Assert.notNull(identityProviderAuthenticationService, "userIdpService must not be null");
    Assert.notNull(identityProviderAuthenticationService, "passwordEncoder must not be null");
    this.identityProviderAuthenticationService = identityProviderAuthenticationService;
    this.passwordEncoder = passwordEncoder;
    this.userDetailsService = userDetailsService;
  }

  public IdentityProviderBindAuthenticationConfigurer(
      IdentityProviderAuthenticationService identityProviderAuthenticationService,
      PasswordEncoder passwordEncoder) {
    super(new IdentityProviderBindUserAuthenticationFilter(), DEFAULT_FILTER_PROCESSES_URI);
    Assert.notNull(identityProviderAuthenticationService, "userIdpService must not be null");
    Assert.notNull(identityProviderAuthenticationService, "passwordEncoder must not be null");
    this.identityProviderAuthenticationService = identityProviderAuthenticationService;
    this.passwordEncoder = passwordEncoder;
  }

  @Override
  public void init(HttpSecurity http) {
    super.init(http);
    putFilterBefore(http, getAuthenticationFilter(), OAuth2LoginAuthenticationFilter.class);

    if (Objects.isNull(userDetailsService)) {
      userDetailsService = getUserDetailsService(http);
    }
    http.authenticationProvider(
        new IdentityProviderAuthenticationProvider(
            userDetailsService, identityProviderAuthenticationService, passwordEncoder));
  }

  @Override
  protected RequestMatcher createLoginProcessingUrlMatcher(String loginProcessingUrl) {
    return PathPatternRequestMatcher.pathPattern(loginProcessingUrl);
  }

  public static IdentityProviderBindAuthenticationConfigurer idpBind(
      UserDetailsService userDetailsService,
      IdentityProviderAuthenticationService identityProviderAuthenticationService,
      PasswordEncoder passwordEncoder) {
    return new IdentityProviderBindAuthenticationConfigurer(
        userDetailsService, identityProviderAuthenticationService, passwordEncoder);
  }

  public static IdentityProviderBindAuthenticationConfigurer idpBind(
      IdentityProviderAuthenticationService identityProviderAuthenticationService,
      PasswordEncoder passwordEncoder) {
    return new IdentityProviderBindAuthenticationConfigurer(
        identityProviderAuthenticationService, passwordEncoder);
  }
}
