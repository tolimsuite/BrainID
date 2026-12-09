package cn.tolim.brainid.protocol.oidc.context;

import static cn.tolim.brainid.communal.constant.ProtocolConstants.APP_CODE;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.OidcEndpointConstants.*;
import static org.springframework.security.oauth2.server.authorization.settings.ConfigurationSettingNames.Token.*;

import cn.tolim.brainid.application.core.ApplicationServiceLoader;
import cn.tolim.brainid.application.core.context.ApplicationContext;
import cn.tolim.brainid.application.core.context.ApplicationContextHolder;
import cn.tolim.brainid.application.core.exception.AppNotConfigException;
import cn.tolim.brainid.application.core.exception.AppNotExistException;
import cn.tolim.brainid.application.oidc.OidcApplicationService;
import cn.tolim.brainid.application.oidc.model.OidcProtocolConfig;
import cn.tolim.brainid.communal.exception.app.AppAccessDeniedException;
import cn.tolim.brainid.core.context.ContextService;
import cn.tolim.brainid.protocol.core.EndpointMatcher;
import cn.tolim.brainid.support.security.userdetails.Application;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.util.SecurityUtils;
import cn.tolim.brainid.support.util.HttpUrlUtils;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.*;
import lombok.Getter;
import org.apache.commons.text.StringSubstitutor;
import org.jspecify.annotations.NonNull;
import org.springframework.security.oauth2.server.authorization.context.AuthorizationServerContext;
import org.springframework.security.oauth2.server.authorization.context.AuthorizationServerContextHolder;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.Assert;
import org.springframework.web.filter.OncePerRequestFilter;

public final class OidcAuthorizationServerContextFilter extends OncePerRequestFilter {

  public static final String SEPARATE =
      "----------------------------------------------------------";

  @Getter private final List<EndpointMatcher> endpointMatchers;

  private final ApplicationServiceLoader applicationServiceLoader;

  public OidcAuthorizationServerContextFilter(
      List<EndpointMatcher> endpointMatchers, ApplicationServiceLoader applicationServiceLoader) {
    Assert.notNull(endpointMatchers, "requestMatchers cannot be null");
    Assert.notNull(applicationServiceLoader, "applicationServiceLoader cannot be null");
    this.applicationServiceLoader = applicationServiceLoader;
    this.endpointMatchers = endpointMatchers;
  }

  @Override
  protected void doFilterInternal(
      @NonNull HttpServletRequest request,
      @NonNull HttpServletResponse response,
      @NonNull FilterChain filterChain)
      throws ServletException, IOException {
    boolean match = false, access = false;
    Map<String, String> variables = new HashMap<>(16);
    for (EndpointMatcher endpointMatcher : endpointMatchers) {
      RequestMatcher requestMatcher = endpointMatcher.getRequestMatcher();
      if (requestMatcher.matches(request)) {
        match = true;
        access = endpointMatcher.getAccess();
        variables = requestMatcher.matcher(request).getVariables();
      }
    }
    if (!match) {
      filterChain.doFilter(request, response);
      return;
    }
    String appCode = variables.get(APP_CODE);

    if (access && SecurityUtils.isAuthenticated()) {
      UserDetails userDetails = SecurityUtils.getCurrentUser();
      Collection<Application> applications = userDetails.getApplications();
      if (applications.stream().noneMatch(application -> application.getCode().equals(appCode))) {
        response.sendError(
            HttpServletResponse.SC_FORBIDDEN, new AppAccessDeniedException().getMessage());
        return;
      }
    }
    try {

      OidcApplicationService applicationService =
          (OidcApplicationService) applicationServiceLoader.getApplicationServiceByAppCode(appCode);
      OidcProtocolConfig config = applicationService.getProtocolConfig(appCode);
      if (Objects.isNull(config)) {
        throw new AppNotExistException();
      }
      if (!config.getConfigured()) {
        throw new AppNotConfigException();
      }

      StringSubstitutor sub = new StringSubstitutor(variables, "{", "}");
      AuthorizationServerSettings providerSettings =
          AuthorizationServerSettings.builder()
              .issuer(
                  sub.replace(
                      HttpUrlUtils.format(
                          ContextService.getPortalPublicBaseUrl() + OIDC_AUTHORIZE_PATH)))
              .authorizationEndpoint(sub.replace(AUTHORIZATION_ENDPOINT))
              .tokenEndpoint(sub.replace(TOKEN_ENDPOINT))
              .jwkSetEndpoint(sub.replace(JWK_SET_ENDPOINT))
              .oidcClientRegistrationEndpoint(sub.replace(OIDC_CLIENT_REGISTRATION_ENDPOINT))
              .tokenIntrospectionEndpoint(sub.replace(TOKEN_INTROSPECTION_ENDPOINT))
              .tokenRevocationEndpoint(sub.replace(TOKEN_REVOCATION_ENDPOINT))
              .oidcUserInfoEndpoint(sub.replace(OIDC_USER_INFO_ENDPOINT))
              .oidcLogoutEndpoint(sub.replace(OIDC_LOGOUT_ENDPOINT))
              .deviceAuthorizationEndpoint(sub.replace(DEVICE_AUTHORIZATION_ENDPOINT))
              .deviceVerificationEndpoint(sub.replace(DEVICE_VERIFICATION_ENDPOINT))
              .setting(ACCESS_TOKEN_FORMAT, config.getAccessTokenFormat())
              .setting(REUSE_REFRESH_TOKENS, config.getReuseRefreshToken())
              .setting(REFRESH_TOKEN_TIME_TO_LIVE, config.getRefreshTokenTimeToLive())
              .setting(AUTHORIZATION_CODE_TIME_TO_LIVE, config.getAuthorizationCodeTimeToLive())
              .setting(DEVICE_CODE_TIME_TO_LIVE, config.getDeviceCodeTimeToLive())
              .setting(ACCESS_TOKEN_TIME_TO_LIVE, config.getAccessTokenTimeToLive())
              .setting(ID_TOKEN_SIGNATURE_ALGORITHM, config.getIdTokenSignatureAlgorithm())
              .build();
      AuthorizationServerContext providerContext =
          new AuthorizationServerContext() {
            @Override
            public String getIssuer() {
              return providerSettings.getIssuer();
            }

            @Override
            public AuthorizationServerSettings getAuthorizationServerSettings() {
              return providerSettings;
            }
          };

      AuthorizationServerContextHolder.setContext(providerContext);
      ApplicationContextHolder.setContext(new DefaultApplicationContext(config));
      filterChain.doFilter(request, response);

    } finally {
      AuthorizationServerContextHolder.resetContext();
      ApplicationContextHolder.resetContext();
    }
  }

  private record DefaultApplicationContext(OidcProtocolConfig config)
      implements ApplicationContext {

    private DefaultApplicationContext {
      Assert.notNull(config, "config cannot be null");
    }

    @Override
    public String getAppId() {
      return this.config.getAppId();
    }

    @Override
    public String getClientId() {
      return config.getClientId();
    }

    @Override
    public String getAppCode() {
      return config.getAppCode();
    }

    @Override
    public String getAppTemplate() {
      return config.getAppTemplate();
    }

    @Override
    public Map<String, Object> getConfig() {
      Map<String, Object> config = new HashMap<>(16);
      config.put(OidcProtocolConfig.class.getName(), this.config);
      return config;
    }
  }
}
