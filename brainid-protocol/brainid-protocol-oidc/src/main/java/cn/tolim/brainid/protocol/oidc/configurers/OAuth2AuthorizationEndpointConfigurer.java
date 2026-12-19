package cn.tolim.brainid.protocol.oidc.configurers;

import static cn.tolim.brainid.communal.constant.ProtocolConstants.OidcEndpointConstants.AUTHORIZATION_ENDPOINT;
import static cn.tolim.brainid.protocol.core.configurer.AuthenticationUtils.getAuthenticationDetailsSource;

import cn.tolim.brainid.protocol.core.EndpointMatcher;
import cn.tolim.brainid.protocol.core.configurer.AbstractConfigurer;
import cn.tolim.brainid.protocol.oidc.authentication.OAuth2AuthorizationImplicitRequestAuthenticationProvider;
import cn.tolim.brainid.protocol.oidc.authentication.OAuth2AuthorizationImplicitRequestAuthenticationToken;
import cn.tolim.brainid.protocol.oidc.authorization.client.OidcConfigRegisteredClientRepositoryWrapper;
import cn.tolim.brainid.protocol.oidc.endpoint.OAuth2AuthorizationEndpointFilter;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.oauth2.core.OAuth2Token;
import org.springframework.security.oauth2.core.oidc.OidcScopes;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2AuthorizationCodeRequestAuthenticationProvider;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2AuthorizationCodeRequestAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenGenerator;
import org.springframework.security.web.authentication.preauth.AbstractPreAuthenticatedProcessingFilter;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

@SuppressWarnings("AlibabaClassNamingShouldBeCamel")
public final class OAuth2AuthorizationEndpointConfigurer extends AbstractConfigurer {

  private RequestMatcher requestMatcher;

  private SessionAuthenticationStrategy sessionAuthenticationStrategy;

  OAuth2AuthorizationEndpointConfigurer(ObjectPostProcessor<Object> objectPostProcessor) {
    super(objectPostProcessor);
  }

  @Override
  public void init(HttpSecurity httpSecurity) {
    sessionAuthenticationStrategy =
        (authentication, request, response) -> {
          SessionRegistry sessionRegistry = httpSecurity.getSharedObject(SessionRegistry.class);

          if (authentication instanceof OAuth2AuthorizationCodeRequestAuthenticationToken token) {
            if (token.getScopes().contains(OidcScopes.OPENID)) {
              if (sessionRegistry.getSessionInformation(request.getSession().getId()) == null) {
                sessionRegistry.registerNewSession(
                    request.getSession().getId(),
                    ((Authentication) token.getPrincipal()).getPrincipal());
              }
            }
          }

          if (authentication
              instanceof OAuth2AuthorizationImplicitRequestAuthenticationToken token) {
            if (token.getScopes().contains(OidcScopes.OPENID)) {
              if (sessionRegistry.getSessionInformation(request.getSession().getId()) == null) {
                sessionRegistry.registerNewSession(
                    request.getSession().getId(),
                    ((Authentication) token.getPrincipal()).getPrincipal());
              }
            }
          }
        };

    this.requestMatcher =
        new OrRequestMatcher(
            PathPatternRequestMatcher.pathPattern(HttpMethod.GET, AUTHORIZATION_ENDPOINT),
            PathPatternRequestMatcher.pathPattern(HttpMethod.POST, AUTHORIZATION_ENDPOINT));

    List<AuthenticationProvider> authenticationProviders =
        createDefaultAuthenticationProviders(httpSecurity);
    authenticationProviders.forEach(authenticationProvider ->
        httpSecurity.authenticationProvider(postProcess(authenticationProvider)));
  }

  @Override
  public void configure(HttpSecurity httpSecurity) {
    AuthenticationManager authenticationManager =
        httpSecurity.getSharedObject(AuthenticationManager.class);
    OAuth2AuthorizationService authorizationService =
        httpSecurity.getSharedObject(OAuth2AuthorizationService.class);
    OAuth2AuthorizationEndpointFilter authorizationEndpointFilter =
        new OAuth2AuthorizationEndpointFilter(
            authorizationService, authenticationManager, AUTHORIZATION_ENDPOINT);

    authorizationEndpointFilter.setSessionAuthenticationStrategy(
        this.sessionAuthenticationStrategy);

    authorizationEndpointFilter.setAuthenticationDetailsSource(
        getAuthenticationDetailsSource(httpSecurity));

    httpSecurity.addFilterBefore(
        postProcess(authorizationEndpointFilter), AbstractPreAuthenticatedProcessingFilter.class);
  }

  private List<AuthenticationProvider> createDefaultAuthenticationProviders(
      HttpSecurity httpSecurity) {
    List<AuthenticationProvider> authenticationProviders = new ArrayList<>();
    OAuth2TokenGenerator<? extends OAuth2Token> tokenGenerator =
        OAuth2ConfigurerUtils.getTokenGenerator(httpSecurity);

    OAuth2AuthorizationCodeRequestAuthenticationProvider
        authorizationCodeRequestAuthenticationProvider =
            new OAuth2AuthorizationCodeRequestAuthenticationProvider(
                new OidcConfigRegisteredClientRepositoryWrapper(
                    OAuth2ConfigurerUtils.getRegisteredClientRepository(httpSecurity)),
                OAuth2ConfigurerUtils.getAuthorizationService(httpSecurity),
                OAuth2ConfigurerUtils.getAuthorizationConsentService(httpSecurity));
    authenticationProviders.add(authorizationCodeRequestAuthenticationProvider);

    OAuth2AuthorizationImplicitRequestAuthenticationProvider
        authenticationImplicitRequestAuthenticationProvider =
            new OAuth2AuthorizationImplicitRequestAuthenticationProvider(
                new OidcConfigRegisteredClientRepositoryWrapper(
                    OAuth2ConfigurerUtils.getRegisteredClientRepository(httpSecurity)),
                OAuth2ConfigurerUtils.getAuthorizationService(httpSecurity),
                OAuth2ConfigurerUtils.getAuthorizationConsentService(httpSecurity),
                tokenGenerator);
    SessionRegistry sessionRegistry = httpSecurity.getSharedObject(SessionRegistry.class);
    if (sessionRegistry != null) {
      authenticationImplicitRequestAuthenticationProvider.setSessionRegistry(sessionRegistry);
    }
    authenticationProviders.add(authenticationImplicitRequestAuthenticationProvider);

    return authenticationProviders;
  }

  @Override
  public EndpointMatcher getEndpointMatcher() {
    return new EndpointMatcher(this.requestMatcher, true);
  }
}
