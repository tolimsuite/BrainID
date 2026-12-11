package cn.tolim.brainid.authentication.dingtalk.filter;

import static cn.tolim.brainid.authentication.core.IdentityProviderType.DINGTALK_OAUTH;
import static cn.tolim.brainid.authentication.core.constant.AuthenticationConstants.PROVIDER_CODE;
import static cn.tolim.brainid.authentication.dingtalk.constant.DingTalkAuthenticationConstants.CORP_ID;
import static cn.tolim.brainid.authentication.dingtalk.constant.DingTalkAuthenticationConstants.URL_AUTHORIZE;
import static cn.tolim.brainid.authentication.dingtalk.filter.DingtalkOAuth2AuthenticationFilter.getLoginUrl;

import cn.tolim.brainid.authentication.core.client.RegisteredIdentityProviderClient;
import cn.tolim.brainid.authentication.core.client.RegisteredIdentityProviderClientRepository;
import cn.tolim.brainid.authentication.core.filter.AbstractIdentityProviderAuthenticationProcessingFilter;
import cn.tolim.brainid.authentication.dingtalk.DingTalkIdentityProviderOAuth2Config;
import cn.tolim.brainid.support.i18n.Messages;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.NonNull;
import org.springframework.http.HttpMethod;
import org.springframework.security.crypto.keygen.Base64StringKeyGenerator;
import org.springframework.security.crypto.keygen.StringKeyGenerator;
import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;
import org.springframework.security.oauth2.core.oidc.OidcScopes;
import org.springframework.security.web.DefaultRedirectStrategy;
import org.springframework.security.web.RedirectStrategy;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

public class DingtalkOAuth2AuthorizationRequestRedirectFilter extends OncePerRequestFilter {

  public static final PathPatternRequestMatcher DINGTALK_OAUTH2_REQUEST_MATCHER =
      PathPatternRequestMatcher.pathPattern(
          HttpMethod.GET, DINGTALK_OAUTH.getAuthorizationPathPrefix() + "/{" + PROVIDER_CODE + "}");

  private final RedirectStrategy authorizationRedirectStrategy = new DefaultRedirectStrategy();

  private final AuthorizationRequestRepository<OAuth2AuthorizationRequest>
      authorizationRequestRepository = new HttpSessionOAuth2AuthorizationRequestRepository();

  private static final StringKeyGenerator DEFAULT_STATE_GENERATOR =
      new Base64StringKeyGenerator(Base64.getUrlEncoder());

  private final RegisteredIdentityProviderClientRepository
      registeredIdentityProviderClientRepository;

  public DingtalkOAuth2AuthorizationRequestRedirectFilter(
      RegisteredIdentityProviderClientRepository registeredIdentityProviderClientRepository) {
    this.registeredIdentityProviderClientRepository = registeredIdentityProviderClientRepository;
  }

  @Override
  protected void doFilterInternal(
      @NonNull HttpServletRequest request,
      @NonNull HttpServletResponse response,
      @NonNull FilterChain filterChain)
      throws IOException, ServletException {
    RequestMatcher.MatchResult matcher = DINGTALK_OAUTH2_REQUEST_MATCHER.matcher(request);
    if (!matcher.isMatch()) {
      filterChain.doFilter(request, response);
      return;
    }
    Map<String, String> variables = matcher.getVariables();
    String providerCode = variables.get(PROVIDER_CODE);
    Optional<RegisteredIdentityProviderClient<DingTalkIdentityProviderOAuth2Config>> optional =
        registeredIdentityProviderClientRepository.findByCode(providerCode);
    if (optional.isEmpty()) {
      throw new OAuth2AuthenticationException(
          new OAuth2Error(AbstractIdentityProviderAuthenticationProcessingFilter.INVALID_IDP),
          Messages.get("error.authentication.idp.not_exist"));
    }
    RegisteredIdentityProviderClient<DingTalkIdentityProviderOAuth2Config> entity = optional.get();
    DingTalkIdentityProviderOAuth2Config config = entity.getConfig();
    if (config == null) {
      throw new OAuth2AuthenticationException(
          new OAuth2Error(
              AbstractIdentityProviderAuthenticationProcessingFilter.INVALID_IDP_CONFIG),
          Messages.get("error.authentication.dingtalk.config_required"));
    }
    OAuth2AuthorizationRequest.Builder builder =
        OAuth2AuthorizationRequest.authorizationCode()
            .clientId(config.getAppKey())
            .authorizationUri(URL_AUTHORIZE)
            .redirectUri(getLoginUrl(entity.getCode()))
            .state(DEFAULT_STATE_GENERATOR.generateKey());
    if (StringUtils.isNotBlank(config.getCorpId())) {
      builder.scope(OidcScopes.OPENID + " corpid");
    } else {
      builder.scope(OidcScopes.OPENID);
    }
    builder.parameters(parameters -> {
      parameters.put(OAuth2ParameterNames.RESPONSE_TYPE, OAuth2ParameterNames.CODE);
      parameters.put("prompt", "consent");
      if (StringUtils.isNotBlank(config.getCorpId())) {
        parameters.put(CORP_ID, config.getCorpId());
      }
    });
    sendRedirectForAuthorization(request, response, builder.build());
  }

  private void sendRedirectForAuthorization(
      HttpServletRequest request,
      HttpServletResponse response,
      OAuth2AuthorizationRequest authorizationRequest)
      throws IOException {
    authorizationRequestRepository.saveAuthorizationRequest(
        authorizationRequest, request, response);
    authorizationRedirectStrategy.sendRedirect(
        request, response, authorizationRequest.getAuthorizationRequestUri());
  }

  public static RequestMatcher getRequestMatcher() {
    return DINGTALK_OAUTH2_REQUEST_MATCHER;
  }
}
