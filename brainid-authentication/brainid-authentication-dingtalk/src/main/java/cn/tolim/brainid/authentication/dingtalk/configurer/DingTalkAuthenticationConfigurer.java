package cn.tolim.brainid.authentication.dingtalk.configurer;

import static cn.tolim.brainid.support.security.util.HttpSecurityFilterOrderRegistrationUtils.putFilterBefore;

import cn.tolim.brainid.authentication.core.IdentityProviderAuthenticationService;
import cn.tolim.brainid.authentication.core.client.RegisteredIdentityProviderClientRepository;
import cn.tolim.brainid.authentication.dingtalk.filter.DingtalkOAuth2AuthenticationFilter;
import cn.tolim.brainid.authentication.dingtalk.filter.DingtalkOAuth2AuthorizationRequestRedirectFilter;
import lombok.NonNull;
import lombok.Setter;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractAuthenticationFilterConfigurer;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestRedirectFilter;
import org.springframework.security.oauth2.client.web.OAuth2LoginAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.Assert;

public final class DingTalkAuthenticationConfigurer
    extends AbstractAuthenticationFilterConfigurer<
        HttpSecurity, DingTalkAuthenticationConfigurer, DingtalkOAuth2AuthenticationFilter> {
  @Setter @NonNull
  private String loginProcessingUrl =
      DingtalkOAuth2AuthenticationFilter.DEFAULT_FILTER_PROCESSES_URI;

  private final RegisteredIdentityProviderClientRepository
      registeredIdentityProviderClientRepository;
  private final IdentityProviderAuthenticationService identityProviderAuthenticationService;

  public DingTalkAuthenticationConfigurer(
      RegisteredIdentityProviderClientRepository registeredIdentityProviderClientRepository,
      IdentityProviderAuthenticationService identityProviderAuthenticationService) {
    Assert.notNull(
        registeredIdentityProviderClientRepository,
        "registeredIdentityProviderClientRepository must not be null");
    Assert.notNull(identityProviderAuthenticationService, "userIdpService must not be null");
    this.registeredIdentityProviderClientRepository = registeredIdentityProviderClientRepository;
    this.identityProviderAuthenticationService = identityProviderAuthenticationService;
  }

  @Override
  protected RequestMatcher createLoginProcessingUrlMatcher(String loginProcessingUrl) {
    return PathPatternRequestMatcher.pathPattern(HttpMethod.GET, loginProcessingUrl);
  }

  @Override
  public void init(HttpSecurity http) {

    this.setAuthenticationFilter(
        new DingtalkOAuth2AuthenticationFilter(
            registeredIdentityProviderClientRepository, identityProviderAuthenticationService));
    putFilterBefore(http, this.getAuthenticationFilter(), OAuth2LoginAuthenticationFilter.class);

    putFilterBefore(
        http,
        new DingtalkOAuth2AuthorizationRequestRedirectFilter(
            registeredIdentityProviderClientRepository),
        OAuth2AuthorizationRequestRedirectFilter.class);

    super.loginProcessingUrl(this.loginProcessingUrl);
    super.init(http);
  }

  public RequestMatcher getRequestMatcher() {
    return new OrRequestMatcher(
        DingtalkOAuth2AuthorizationRequestRedirectFilter.getRequestMatcher(),
        DingtalkOAuth2AuthenticationFilter.getRequestMatcher());
  }

  public static DingTalkAuthenticationConfigurer dingTalkOAuth2(
      RegisteredIdentityProviderClientRepository registeredIdentityProviderClientRepository,
      IdentityProviderAuthenticationService identityProviderAuthenticationService) {
    return new DingTalkAuthenticationConfigurer(
        registeredIdentityProviderClientRepository, identityProviderAuthenticationService);
  }
}
