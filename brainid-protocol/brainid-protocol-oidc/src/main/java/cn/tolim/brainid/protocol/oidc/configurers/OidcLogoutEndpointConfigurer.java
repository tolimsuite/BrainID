package cn.tolim.brainid.protocol.oidc.configurers;

import static cn.tolim.brainid.protocol.oidc.constant.OidcProtocolConstants.OIDC_ERROR_URI;

import cn.tolim.brainid.communal.constant.ProtocolConstants;
import cn.tolim.brainid.core.context.ContextService;
import cn.tolim.brainid.protocol.core.EndpointMatcher;
import cn.tolim.brainid.protocol.core.configurer.AbstractConfigurer;
import cn.tolim.brainid.protocol.oidc.authorization.client.OidcConfigRegisteredClientRepositoryWrapper;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;
import org.springframework.security.oauth2.server.authorization.oidc.authentication.OidcLogoutAuthenticationProvider;
import org.springframework.security.oauth2.server.authorization.oidc.authentication.OidcLogoutAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.oidc.web.OidcLogoutEndpointFilter;
import org.springframework.security.oauth2.server.authorization.oidc.web.authentication.OidcLogoutAuthenticationConverter;
import org.springframework.security.web.DefaultRedirectStrategy;
import org.springframework.security.web.RedirectStrategy;
import org.springframework.security.web.authentication.AuthenticationConverter;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.DelegatingAuthenticationConverter;
import org.springframework.security.web.authentication.logout.*;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

public final class OidcLogoutEndpointConfigurer extends AbstractConfigurer {

  private RequestMatcher requestMatcher;
  private final LogoutHandler logoutHandler = new SecurityContextLogoutHandler();
  private final RedirectStrategy redirectStrategy = new DefaultRedirectStrategy();
  private final LogoutSuccessHandler logoutSuccessHandler = this::logoutSuccessHandler;
  private final AuthenticationSuccessHandler authenticationSuccessHandler = this::performLogout;
  private final AuthenticationFailureHandler authenticationFailureHandler = this::sendErrorResponse;

  OidcLogoutEndpointConfigurer(ObjectPostProcessor<Object> objectPostProcessor) {
    super(objectPostProcessor);
  }

  @Override
  public void init(HttpSecurity httpSecurity) {
    this.requestMatcher =
        new OrRequestMatcher(
            PathPatternRequestMatcher.pathPattern(
                HttpMethod.GET, ProtocolConstants.OidcEndpointConstants.OIDC_LOGOUT_ENDPOINT),
            PathPatternRequestMatcher.pathPattern(
                HttpMethod.POST, ProtocolConstants.OidcEndpointConstants.OIDC_LOGOUT_ENDPOINT));

    List<AuthenticationProvider> authenticationProviders =
        createDefaultAuthenticationProviders(httpSecurity);
    authenticationProviders.forEach(authenticationProvider ->
        httpSecurity.authenticationProvider(postProcess(authenticationProvider)));
  }

  @Override
  public void configure(HttpSecurity httpSecurity) {
    AuthenticationManager authenticationManager =
        httpSecurity.getSharedObject(AuthenticationManager.class);
    OidcLogoutEndpointFilter oidcLogoutEndpointFilter =
        new OidcLogoutEndpointFilter(
            authenticationManager, ProtocolConstants.OidcEndpointConstants.OIDC_LOGOUT_ENDPOINT);
    oidcLogoutEndpointFilter.setAuthenticationSuccessHandler(this.authenticationSuccessHandler);
    oidcLogoutEndpointFilter.setAuthenticationFailureHandler(this.authenticationFailureHandler);
    List<AuthenticationConverter> authenticationConverters =
        createDefaultAuthenticationConverters();
    oidcLogoutEndpointFilter.setAuthenticationConverter(
        new DelegatingAuthenticationConverter(authenticationConverters));
    httpSecurity.addFilterBefore(postProcess(oidcLogoutEndpointFilter), LogoutFilter.class);
  }

  @Override
  public EndpointMatcher getEndpointMatcher() {
    return new EndpointMatcher(this.requestMatcher, false);
  }

  private static List<AuthenticationConverter> createDefaultAuthenticationConverters() {
    List<AuthenticationConverter> authenticationConverters = new ArrayList<>();

    authenticationConverters.add(new OidcLogoutAuthenticationConverter());

    return authenticationConverters;
  }

  private static List<AuthenticationProvider> createDefaultAuthenticationProviders(
      HttpSecurity httpSecurity) {
    List<AuthenticationProvider> authenticationProviders = new ArrayList<>();

    OidcLogoutAuthenticationProvider oidcLogoutAuthenticationProvider =
        new OidcLogoutAuthenticationProvider(
            new OidcConfigRegisteredClientRepositoryWrapper(
                OAuth2ConfigurerUtils.getRegisteredClientRepository(httpSecurity)),
            OAuth2ConfigurerUtils.getAuthorizationService(httpSecurity),
            httpSecurity.getSharedObject(SessionRegistry.class));
    authenticationProviders.add(oidcLogoutAuthenticationProvider);

    return authenticationProviders;
  }

  private void sendErrorResponse(
      HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
      throws IOException {

    OAuth2Error error = ((OAuth2AuthenticationException) exception).getError();
    OAuth2Error responseError =
        new OAuth2Error(error.getErrorCode(), error.getDescription(), OIDC_ERROR_URI);
    response.sendError(HttpStatus.BAD_REQUEST.value(), responseError.toString());
  }

  private void performLogout(
      HttpServletRequest request, HttpServletResponse response, Authentication authentication)
      throws IOException, ServletException {

    OidcLogoutAuthenticationToken oidcLogoutAuthentication =
        (OidcLogoutAuthenticationToken) authentication;

    if (oidcLogoutAuthentication.isPrincipalAuthenticated()
        && StringUtils.hasText(oidcLogoutAuthentication.getSessionId())) {

      this.logoutHandler.logout(
          request, response, (Authentication) oidcLogoutAuthentication.getPrincipal());
    }

    if (oidcLogoutAuthentication.isAuthenticated()
        && StringUtils.hasText(oidcLogoutAuthentication.getPostLogoutRedirectUri())) {

      UriComponentsBuilder uriBuilder =
          UriComponentsBuilder.fromUriString(oidcLogoutAuthentication.getPostLogoutRedirectUri());
      String redirectUri;
      if (StringUtils.hasText(oidcLogoutAuthentication.getState())) {
        uriBuilder.queryParam(
            OAuth2ParameterNames.STATE,
            UriUtils.encode(oidcLogoutAuthentication.getState(), StandardCharsets.UTF_8));
      }
      redirectUri = uriBuilder.build(true).toUriString();

      this.redirectStrategy.sendRedirect(request, response, redirectUri);
    } else {

      this.logoutSuccessHandler.onLogoutSuccess(
          request, response, (Authentication) oidcLogoutAuthentication.getPrincipal());
    }
  }

  private void logoutSuccessHandler(
      HttpServletRequest request, HttpServletResponse response, Authentication authentication)
      throws ServletException, IOException {
    SimpleUrlLogoutSuccessHandler urlLogoutSuccessHandler = new SimpleUrlLogoutSuccessHandler();
    urlLogoutSuccessHandler.setDefaultTargetUrl(ContextService.getPortalLoginUrl());
    urlLogoutSuccessHandler.onLogoutSuccess(request, response, authentication);
  }
}
