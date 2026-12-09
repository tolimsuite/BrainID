package cn.tolim.brainid.authentication.feishu.configurer;

import static cn.tolim.brainid.support.security.util.HttpSecurityFilterOrderRegistrationUtils.putFilterBefore;

import cn.tolim.brainid.authentication.core.IdentityProviderAuthenticationService;
import cn.tolim.brainid.authentication.core.client.RegisteredIdentityProviderClientRepository;
import cn.tolim.brainid.authentication.feishu.filter.FeiShuAuthorizationRequestRedirectFilter;
import cn.tolim.brainid.authentication.feishu.filter.FeiShuLoginAuthenticationFilter;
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

public final class FeiShuAuthenticationConfigurer
    extends AbstractAuthenticationFilterConfigurer<
        HttpSecurity, FeiShuAuthenticationConfigurer, FeiShuLoginAuthenticationFilter> {
  @Setter @NonNull
  private String loginProcessingUrl = FeiShuLoginAuthenticationFilter.DEFAULT_FILTER_PROCESSES_URI;

  private final RegisteredIdentityProviderClientRepository
      registeredIdentityProviderClientRepository;
  private final IdentityProviderAuthenticationService identityProviderAuthenticationService;

  public FeiShuAuthenticationConfigurer(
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
        new FeiShuLoginAuthenticationFilter(
            registeredIdentityProviderClientRepository, identityProviderAuthenticationService));
    putFilterBefore(http, this.getAuthenticationFilter(), OAuth2LoginAuthenticationFilter.class);

    putFilterBefore(
        http,
        new FeiShuAuthorizationRequestRedirectFilter(registeredIdentityProviderClientRepository),
        OAuth2AuthorizationRequestRedirectFilter.class);

    super.loginProcessingUrl(this.loginProcessingUrl);
    super.init(http);
  }

  public RequestMatcher getRequestMatcher() {
    return new OrRequestMatcher(
        FeiShuAuthorizationRequestRedirectFilter.getRequestMatcher(),
        FeiShuLoginAuthenticationFilter.getRequestMatcher());
  }

  public static FeiShuAuthenticationConfigurer feiShuOAuth2(
      RegisteredIdentityProviderClientRepository registeredIdentityProviderClientRepository,
      IdentityProviderAuthenticationService identityProviderAuthenticationService) {
    return new FeiShuAuthenticationConfigurer(
        registeredIdentityProviderClientRepository, identityProviderAuthenticationService);
  }
}
