package cn.tolim.brainid.authentication.feishu.filter;

import static cn.tolim.brainid.authentication.core.IdentityProviderType.FEISHU_OAUTH;
import static cn.tolim.brainid.authentication.core.constant.AuthenticationConstants.PROVIDER_CODE;
import static cn.tolim.brainid.authentication.feishu.constant.FeiShuAuthenticationConstants.AUTHORIZATION_REQUEST;
import static cn.tolim.brainid.authentication.feishu.constant.FeiShuAuthenticationConstants.CLIENT_ID;
import static cn.tolim.brainid.authentication.feishu.constant.FeiShuAuthenticationConstants.CODE;
import static cn.tolim.brainid.authentication.feishu.filter.FeiShuLoginAuthenticationFilter.getLoginUrl;

import cn.tolim.brainid.authentication.core.client.RegisteredIdentityProviderClient;
import cn.tolim.brainid.authentication.core.client.RegisteredIdentityProviderClientRepository;
import cn.tolim.brainid.authentication.core.filter.AbstractIdentityProviderAuthenticationProcessingFilter;
import cn.tolim.brainid.authentication.feishu.FeiShuIdentityProviderOAuth2Config;
import cn.tolim.brainid.support.i18n.Messages;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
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
import org.springframework.security.web.DefaultRedirectStrategy;
import org.springframework.security.web.RedirectStrategy;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.Assert;
import org.springframework.web.filter.OncePerRequestFilter;

public class FeiShuAuthorizationRequestRedirectFilter extends OncePerRequestFilter {

  public static final PathPatternRequestMatcher FEI_SHU_SCAN_CODE_REQUEST_MATCHER =
      PathPatternRequestMatcher.pathPattern(
          HttpMethod.GET, FEISHU_OAUTH.getAuthorizationPathPrefix() + "/{" + PROVIDER_CODE + "}");

  private final AuthorizationRequestRepository<OAuth2AuthorizationRequest>
      authorizationRequestRepository = new HttpSessionOAuth2AuthorizationRequestRepository();

  private static final StringKeyGenerator DEFAULT_STATE_GENERATOR =
      new Base64StringKeyGenerator(Base64.getUrlEncoder());

  private final RegisteredIdentityProviderClientRepository
      registeredIdentityProviderClientRepository;

  public FeiShuAuthorizationRequestRedirectFilter(
      RegisteredIdentityProviderClientRepository registeredIdentityProviderClientRepository) {
    this.registeredIdentityProviderClientRepository = registeredIdentityProviderClientRepository;
  }

  @Override
  protected void doFilterInternal(
      @NonNull HttpServletRequest request,
      @NonNull HttpServletResponse response,
      @NonNull FilterChain filterChain)
      throws IOException, ServletException {
    RequestMatcher.MatchResult matcher = FEI_SHU_SCAN_CODE_REQUEST_MATCHER.matcher(request);
    if (!matcher.isMatch()) {
      filterChain.doFilter(request, response);
      return;
    }
    Map<String, String> variables = matcher.getVariables();
    String providerCode = variables.get(PROVIDER_CODE);
    Optional<RegisteredIdentityProviderClient<FeiShuIdentityProviderOAuth2Config>> optional =
        registeredIdentityProviderClientRepository.findByCode(providerCode);
    if (optional.isEmpty()) {
      throw new OAuth2AuthenticationException(
          new OAuth2Error(AbstractIdentityProviderAuthenticationProcessingFilter.INVALID_IDP),
          Messages.get("error.authentication.idp.not_exist"));
    }
    RegisteredIdentityProviderClient<FeiShuIdentityProviderOAuth2Config> entity = optional.get();
    FeiShuIdentityProviderOAuth2Config config = entity.getConfig();
    Assert.notNull(config, "Feishu OAuth configuration must not be null");
    Map<String, Object> attributes = new HashMap<>();
    attributes.put(OAuth2ParameterNames.RESPONSE_TYPE, CODE);
    OAuth2AuthorizationRequest.Builder builder =
        OAuth2AuthorizationRequest.authorizationCode()
            .clientId(config.getAppId())
            .authorizationUri(AUTHORIZATION_REQUEST)
            .redirectUri(getLoginUrl(entity.getCode()))
            .state(DEFAULT_STATE_GENERATOR.generateKey())
            .attributes(attributes);
    builder.parameters(parameters -> {
      Map<String, Object> linkedParameters = new LinkedHashMap<>();
      parameters.forEach((key, value) -> {
        if (OAuth2ParameterNames.CLIENT_ID.equals(key)) {
          linkedParameters.put(CLIENT_ID, value);
        }
        if (OAuth2ParameterNames.STATE.equals(key)) {
          linkedParameters.put(OAuth2ParameterNames.STATE, value);
        }
        if (OAuth2ParameterNames.REDIRECT_URI.equals(key)) {
          linkedParameters.put(OAuth2ParameterNames.REDIRECT_URI, value);
        }
        if (OAuth2ParameterNames.RESPONSE_TYPE.equals(key)) {
          linkedParameters.put(OAuth2ParameterNames.RESPONSE_TYPE, value);
        }
      });
      parameters.clear();
      parameters.putAll(linkedParameters);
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

  private final RedirectStrategy authorizationRedirectStrategy = new DefaultRedirectStrategy();

  public static RequestMatcher getRequestMatcher() {
    return FEI_SHU_SCAN_CODE_REQUEST_MATCHER;
  }
}
