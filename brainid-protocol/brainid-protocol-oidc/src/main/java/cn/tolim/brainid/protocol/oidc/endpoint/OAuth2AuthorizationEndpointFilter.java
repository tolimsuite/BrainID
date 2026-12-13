package cn.tolim.brainid.protocol.oidc.endpoint;

import static cn.tolim.brainid.protocol.oidc.constant.OidcProtocolConstants.OIDC_ERROR_URI;
import static cn.tolim.brainid.protocol.oidc.endpoint.OAuth2EndpointUtils.appendUrl;
import static cn.tolim.brainid.protocol.oidc.endpoint.OAuth2ParameterNames.FRAGMENT;
import static cn.tolim.brainid.protocol.oidc.endpoint.OAuth2ParameterNames.RESPONSE_MODE;
import static cn.tolim.brainid.protocol.oidc.endpoint.authentication.OAuth2AuthorizationImplicitRequestAuthenticationConverter.ID_TOKEN;
import static cn.tolim.brainid.protocol.oidc.endpoint.authentication.OAuth2AuthorizationImplicitRequestAuthenticationConverter.TOKEN;
import static org.springframework.security.oauth2.core.OAuth2ErrorCodes.UNSUPPORTED_RESPONSE_TYPE;
import static org.springframework.security.oauth2.core.OAuth2TokenIntrospectionClaimNames.TOKEN_TYPE;
import static org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames.*;

import cn.tolim.brainid.application.core.context.ApplicationContext;
import cn.tolim.brainid.application.core.context.ApplicationContextHolder;
import cn.tolim.brainid.application.oidc.model.OidcProtocolConfig;
import cn.tolim.brainid.protocol.oidc.authentication.OAuth2AuthorizationImplicitAccessTokenAuthenticationToken;
import cn.tolim.brainid.protocol.oidc.authentication.OAuth2AuthorizationImplicitRequestAuthenticationException;
import cn.tolim.brainid.protocol.oidc.authentication.OAuth2AuthorizationImplicitRequestAuthenticationToken;
import cn.tolim.brainid.protocol.oidc.endpoint.authentication.OAuth2AuthorizationImplicitRequestAuthenticationConverter;
import cn.tolim.brainid.support.i18n.Messages;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.RandomStringUtils;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.NonNull;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationDetailsSource;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;
import org.springframework.security.oauth2.core.oidc.OidcScopes;
import org.springframework.security.oauth2.core.oidc.endpoint.OidcParameterNames;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2AuthorizationCodeRequestAuthenticationException;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2AuthorizationCodeRequestAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.web.authentication.OAuth2AuthorizationCodeRequestAuthenticationConverter;
import org.springframework.security.web.DefaultRedirectStrategy;
import org.springframework.security.web.RedirectStrategy;
import org.springframework.security.web.authentication.AuthenticationConverter;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.*;
import org.springframework.util.Assert;
import org.springframework.util.CollectionUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

@SuppressWarnings("AlibabaClassNamingShouldBeCamel")
public final class OAuth2AuthorizationEndpointFilter extends OncePerRequestFilter {

  private static final String DEFAULT_AUTHORIZATION_ENDPOINT_URI = "/oauth2/authorize";
  private static final Authentication ANONYMOUS_AUTHENTICATION =
      new AnonymousAuthenticationToken(
          "anonymous", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));

  public OAuth2AuthorizationEndpointFilter(
      AuthenticationManager authenticationManager,
      OAuth2AuthorizationService authorizationService) {
    this(authorizationService, authenticationManager, DEFAULT_AUTHORIZATION_ENDPOINT_URI);
  }

  public OAuth2AuthorizationEndpointFilter(
      OAuth2AuthorizationService authorizationService,
      AuthenticationManager authenticationManager,
      String authorizationEndpointUri) {
    this.authorizationService = authorizationService;
    Assert.notNull(authenticationManager, "authenticationManager cannot be null");
    Assert.hasText(authorizationEndpointUri, "authorizationEndpointUri cannot be empty");
    this.authenticationManager = authenticationManager;
    this.authorizationEndpointMatcher = createDefaultRequestMatcher(authorizationEndpointUri);
    this.authenticationConverter =
        request -> {
          if (isRequestWithoutParams(request)) {

            ApplicationContext context = ApplicationContextHolder.getApplicationContext();
            String clientId = context.getClientId();
            OidcProtocolConfig config =
                (OidcProtocolConfig) context.getConfig().get(OidcProtocolConfig.class.getName());

            String authorizationUri = request.getRequestURL().toString();

            Authentication principal = SecurityContextHolder.getContext().getAuthentication();
            if (principal == null) {
              principal = ANONYMOUS_AUTHENTICATION;
            }

            if (CollectionUtils.isEmpty(config.getRedirectUris())) {
              OAuth2Error error =
                  new OAuth2Error(
                      OAuth2ErrorCodes.INVALID_REQUEST,
                      Messages.get(
                          "error.protocol.oidc.oauth2_parameter",
                          OAuth2ParameterNames.REDIRECT_URI),
                      null);
              throw new OAuth2AuthorizationCodeRequestAuthenticationException(error, null);
            }
            return new OAuth2AuthorizationCodeRequestAuthenticationToken(
                authorizationUri,
                clientId,
                principal,
                new ArrayList<>(config.getRedirectUris()).get(0),
                RandomStringUtils.secure().nextAlphanumeric(32).toLowerCase(),
                config.getGrantScopes(),
                null);
          }
          try {

            return new OAuth2AuthorizationCodeRequestAuthenticationConverter().convert(request);
          } catch (OAuth2AuthorizationCodeRequestAuthenticationException e) {

            if (UNSUPPORTED_RESPONSE_TYPE.equals(e.getError().getErrorCode())) {
              return new OAuth2AuthorizationImplicitRequestAuthenticationConverter()
                  .convert(request);
            }
            throw e;
          }
        };
  }

  private static RequestMatcher createDefaultRequestMatcher(String authorizationEndpointUri) {

    RequestMatcher authorizationRequestGetMatcher =
        PathPatternRequestMatcher.pathPattern(HttpMethod.GET, authorizationEndpointUri);

    RequestMatcher authorizationRequestPostMatcher =
        PathPatternRequestMatcher.pathPattern(HttpMethod.POST, authorizationEndpointUri);

    RequestMatcher openidScopeMatcher =
        request -> {
          String scope = request.getParameter(OAuth2ParameterNames.SCOPE);
          return StringUtils.isNotBlank(scope) && scope.contains(OidcScopes.OPENID);
        };

    RequestMatcher responseTypeParameterMatcher =
        request -> request.getParameter(OAuth2ParameterNames.RESPONSE_TYPE) != null;

    RequestMatcher authorizationRequestMatcher =
        new OrRequestMatcher(
            authorizationRequestGetMatcher,
            new AndRequestMatcher(
                authorizationRequestPostMatcher, responseTypeParameterMatcher, openidScopeMatcher));
    RequestMatcher authorizationConsentMatcher =
        new AndRequestMatcher(
            authorizationRequestPostMatcher,
            new NegatedRequestMatcher(responseTypeParameterMatcher));

    return new OrRequestMatcher(authorizationRequestMatcher, authorizationConsentMatcher);
  }

  @Override
  protected void doFilterInternal(
      @NonNull HttpServletRequest request,
      @NonNull HttpServletResponse response,
      @NonNull FilterChain filterChain)
      throws ServletException, IOException {

    if (!this.authorizationEndpointMatcher.matches(request)) {
      filterChain.doFilter(request, response);
      return;
    }

    try {

      Authentication authentication = this.authenticationConverter.convert(request);
      if (authentication instanceof AbstractAuthenticationToken) {
        ((AbstractAuthenticationToken) authentication)
            .setDetails(this.authenticationDetailsSource.buildDetails(request));
      }

      Authentication authenticationResult = this.authenticationManager.authenticate(authentication);

      if (!authenticationResult.isAuthenticated()) {

        filterChain.doFilter(request, response);
        return;
      }
      this.sessionAuthenticationStrategy.onAuthentication(authenticationResult, request, response);
      this.authenticationSuccessHandler.onAuthenticationSuccess(
          request, response, authenticationResult);
    } catch (OAuth2AuthenticationException ex) {
      if (this.logger.isTraceEnabled()) {
        this.logger.trace(
            Messages.get("log.protocol.authorization_request_failed", ex.getError()), ex);
      }
      this.authenticationFailureHandler.onAuthenticationFailure(request, response, ex);
    }
  }

  private void sendAuthorizationResponse(
      HttpServletRequest request, HttpServletResponse response, Authentication authentication)
      throws IOException {

    if (authentication
        instanceof OAuth2AuthorizationCodeRequestAuthenticationToken authenticationToken) {
      UriComponentsBuilder uriBuilder =
          UriComponentsBuilder.fromUriString(Objects.toString(authenticationToken.getRedirectUri()))
              .queryParam(
                  OAuth2ParameterNames.CODE,
                  ObjectUtils.isNotEmpty(authenticationToken.getAuthorizationCode())
                      ? authenticationToken.getAuthorizationCode().getTokenValue()
                      : "");
      if (StringUtils.isNotBlank(authenticationToken.getState())) {
        uriBuilder.queryParam(
            OAuth2ParameterNames.STATE,
            UriUtils.encode(authenticationToken.getState(), StandardCharsets.UTF_8));
      }

      String redirectUri = uriBuilder.build(true).toUriString();
      this.redirectStrategy.sendRedirect(request, response, redirectUri);
      return;
    }

    if (authentication
        instanceof OAuth2AuthorizationImplicitAccessTokenAuthenticationToken authenticationToken) {
      Map<String, Object> vars = new LinkedHashMap<>();
      Map<String, String> keys = new HashMap<>();

      String responseType =
          (String) authenticationToken.getAdditionalParameters().get(RESPONSE_TYPE);
      Set<String> responseTypes =
          new HashSet<>(
              Arrays.asList(
                  org.springframework.util.StringUtils.delimitedListToStringArray(
                      responseType, " ")));

      if (responseTypes.contains(TOKEN.getValue())) {
        OAuth2AccessToken accessToken = authenticationToken.getAccessToken();
        vars.put(TOKEN_TYPE, accessToken.getTokenType().getValue());
        vars.put(ACCESS_TOKEN, accessToken.getTokenValue());
        if (accessToken.getIssuedAt() != null && accessToken.getExpiresAt() != null) {
          vars.put(
              EXPIRES_IN,
              ChronoUnit.SECONDS.between(accessToken.getIssuedAt(), accessToken.getExpiresAt()));
        }
      }

      if (responseTypes.contains(ID_TOKEN.getValue())) {
        vars.put(
            OidcParameterNames.ID_TOKEN,
            authenticationToken.getAdditionalParameters().get(OidcParameterNames.ID_TOKEN));
      }

      String state = (String) authenticationToken.getAdditionalParameters().get(STATE);

      String redirectUri = (String) authenticationToken.getAdditionalParameters().get(REDIRECT_URI);
      if (org.springframework.util.StringUtils.hasText(state)) {
        vars.put(OAuth2ParameterNames.STATE, state);
      }
      String responseMode =
          (String) authenticationToken.getAdditionalParameters().get(RESPONSE_MODE);

      if (StringUtils.isBlank(responseMode) || StringUtils.equals(responseMode, FRAGMENT)) {
        redirectUri = appendUrl(redirectUri, vars, keys, true);
      } else {
        redirectUri = appendUrl(redirectUri, vars, keys, false);
      }
      this.redirectStrategy.sendRedirect(request, response, redirectUri);
    }
  }

  private void sendErrorResponse(
      HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
      throws IOException {
    OAuth2Error error = null;
    AbstractAuthenticationToken requestAuthenticationToken = null;
    String redirectUri = null;
    String state = null;

    if (exception instanceof OAuth2AuthorizationImplicitRequestAuthenticationException e) {
      error = e.getError();

      OAuth2AuthorizationImplicitRequestAuthenticationToken authenticationToken =
          e.getAuthorizationImplicitRequestAuthenticationToken();
      if (!Objects.isNull(authenticationToken)) {
        requestAuthenticationToken = authenticationToken;

        redirectUri = authenticationToken.getRedirectUri();

        state = authenticationToken.getState();
      }
    }

    if (exception instanceof OAuth2AuthorizationCodeRequestAuthenticationException e) {
      error = e.getError();

      OAuth2AuthorizationCodeRequestAuthenticationToken authenticationToken =
          e.getAuthorizationCodeRequestAuthentication();
      if (!Objects.isNull(authenticationToken)) {
        requestAuthenticationToken = authenticationToken;

        redirectUri = authenticationToken.getRedirectUri();

        state = authenticationToken.getState();
      }
    }

    if (Objects.isNull(error)) {
      return;
    }

    OAuth2Error responseError =
        new OAuth2Error(error.getErrorCode(), error.getDescription(), OIDC_ERROR_URI);

    if (Objects.isNull(requestAuthenticationToken) || !StringUtils.isNotBlank(redirectUri)) {
      response.sendError(HttpStatus.BAD_REQUEST.value(), responseError.toString());
      return;
    }

    if (this.logger.isTraceEnabled()) {
      this.logger.trace(Messages.get("log.protocol.oidc.redirecting_to_client"));
    }

    UriComponentsBuilder uriBuilder =
        UriComponentsBuilder.fromUriString(redirectUri)
            .queryParam(OAuth2ParameterNames.ERROR, responseError.getErrorCode());
    if (StringUtils.isNotBlank(responseError.getDescription())) {
      uriBuilder.queryParam(
          OAuth2ParameterNames.ERROR_DESCRIPTION,
          UriUtils.encode(responseError.getDescription(), StandardCharsets.UTF_8));
    }
    if (StringUtils.isNotBlank(responseError.getUri())) {
      uriBuilder.queryParam(
          OAuth2ParameterNames.ERROR_URI,
          UriUtils.encode(responseError.getUri(), StandardCharsets.UTF_8));
    }
    if (StringUtils.isNotBlank(state)) {
      uriBuilder.queryParam(
          OAuth2ParameterNames.STATE, UriUtils.encode(state, StandardCharsets.UTF_8));
    }

    redirectUri = uriBuilder.build(true).toUriString();
    this.redirectStrategy.sendRedirect(request, response, redirectUri);
  }

  private boolean isRequestWithoutParams(HttpServletRequest request) {
    Map<String, String[]> paramMap = request.getParameterMap();
    return paramMap.isEmpty();
  }

  private final OAuth2AuthorizationService authorizationService;

  private final AuthenticationManager authenticationManager;

  private final RequestMatcher authorizationEndpointMatcher;

  private final RedirectStrategy redirectStrategy = new DefaultRedirectStrategy();

  private AuthenticationDetailsSource<HttpServletRequest, ?> authenticationDetailsSource =
      new WebAuthenticationDetailsSource();

  private AuthenticationConverter authenticationConverter;

  private AuthenticationSuccessHandler authenticationSuccessHandler =
      this::sendAuthorizationResponse;

  private AuthenticationFailureHandler authenticationFailureHandler = this::sendErrorResponse;

  private SessionAuthenticationStrategy sessionAuthenticationStrategy =
      (authentication, request, response) -> {};

  public void setAuthenticationDetailsSource(
      AuthenticationDetailsSource<HttpServletRequest, ?> authenticationDetailsSource) {
    Assert.notNull(authenticationDetailsSource, "authenticationDetailsSource cannot be null");
    this.authenticationDetailsSource = authenticationDetailsSource;
  }

  public void setAuthenticationConverter(AuthenticationConverter authenticationConverter) {
    Assert.notNull(authenticationConverter, "authenticationConverter cannot be null");
    this.authenticationConverter = authenticationConverter;
  }

  public void setAuthenticationSuccessHandler(
      AuthenticationSuccessHandler authenticationSuccessHandler) {
    Assert.notNull(authenticationSuccessHandler, "authenticationSuccessHandler cannot be null");
    this.authenticationSuccessHandler = authenticationSuccessHandler;
  }

  public void setAuthenticationFailureHandler(
      AuthenticationFailureHandler authenticationFailureHandler) {
    Assert.notNull(authenticationFailureHandler, "authenticationFailureHandler cannot be null");
    this.authenticationFailureHandler = authenticationFailureHandler;
  }

  public void setSessionAuthenticationStrategy(
      SessionAuthenticationStrategy sessionAuthenticationStrategy) {
    Assert.notNull(sessionAuthenticationStrategy, "sessionAuthenticationStrategy cannot be null");
    this.sessionAuthenticationStrategy = sessionAuthenticationStrategy;
  }
}
