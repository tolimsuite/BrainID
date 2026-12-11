package cn.tolim.brainid.authentication.feishu.filter;

import static cn.tolim.brainid.authentication.core.IdentityProviderType.FEISHU_OAUTH;
import static cn.tolim.brainid.authentication.core.constant.AuthenticationConstants.INVALID_CODE_PARAMETER_ERROR_CODE;
import static cn.tolim.brainid.authentication.core.constant.AuthenticationConstants.INVALID_STATE_PARAMETER_ERROR_CODE;
import static cn.tolim.brainid.authentication.core.constant.AuthenticationConstants.PROVIDER_CODE;
import static cn.tolim.brainid.authentication.feishu.constant.FeiShuAuthenticationConstants.ACCESS_TOKEN;
import static cn.tolim.brainid.authentication.feishu.constant.FeiShuAuthenticationConstants.CLIENT_ID;
import static cn.tolim.brainid.authentication.feishu.constant.FeiShuAuthenticationConstants.CLIENT_SECRET;
import static cn.tolim.brainid.authentication.feishu.constant.FeiShuAuthenticationConstants.OPEN_ID;
import static cn.tolim.brainid.authentication.feishu.constant.FeiShuAuthenticationConstants.USER_INFO;

import cn.tolim.brainid.authentication.core.IdentityProviderAuthenticationService;
import cn.tolim.brainid.authentication.core.authentication.IdentityProviderUserDetails;
import cn.tolim.brainid.authentication.core.client.RegisteredIdentityProviderClient;
import cn.tolim.brainid.authentication.core.client.RegisteredIdentityProviderClientRepository;
import cn.tolim.brainid.authentication.core.filter.AbstractIdentityProviderAuthenticationProcessingFilter;
import cn.tolim.brainid.authentication.feishu.FeiShuIdentityProviderOAuth2Config;
import cn.tolim.brainid.core.context.ContextService;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.util.HttpUrlUtils;
import cn.tolim.brainid.support.util.JsonUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import java.util.Objects;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

public class FeiShuLoginAuthenticationFilter
    extends AbstractIdentityProviderAuthenticationProcessingFilter {

  public static final String DEFAULT_FILTER_PROCESSES_URI =
      FEISHU_OAUTH.getLoginPathPrefix() + "/" + "{" + PROVIDER_CODE + "}";

  public static final PathPatternRequestMatcher REQUEST_MATCHER =
      PathPatternRequestMatcher.pathPattern(HttpMethod.GET, DEFAULT_FILTER_PROCESSES_URI);

  private final RestClient restClient;

  public FeiShuLoginAuthenticationFilter(
      RegisteredIdentityProviderClientRepository registeredIdentityProviderClientRepository,
      IdentityProviderAuthenticationService identityProviderAuthenticationService) {
    this(
        registeredIdentityProviderClientRepository,
        identityProviderAuthenticationService,
        RestClient.create());
  }

  FeiShuLoginAuthenticationFilter(
      RegisteredIdentityProviderClientRepository registeredIdentityProviderClientRepository,
      IdentityProviderAuthenticationService identityProviderAuthenticationService,
      RestClient restClient) {
    super(
        REQUEST_MATCHER,
        identityProviderAuthenticationService,
        registeredIdentityProviderClientRepository);
    this.restClient = restClient;
  }

  @Override
  public Authentication attemptAuthentication(
      HttpServletRequest request, HttpServletResponse response)
      throws AuthenticationException, IOException {
    OAuth2AuthorizationRequest authorizationRequest =
        getOauth2AuthorizationRequest(request, response);
    RequestMatcher.MatchResult matcher = REQUEST_MATCHER.matcher(request);
    Map<String, String> variables = matcher.getVariables();
    String providerCode = variables.get(PROVIDER_CODE);
    String code = request.getParameter(OAuth2ParameterNames.CODE);
    if (StringUtils.isEmpty(code)) {
      logger.error(Messages.get("log.authentication.feishu.login_missing_code"));
      throw oauth2Error(INVALID_CODE_PARAMETER_ERROR_CODE);
    }
    String state = request.getParameter(OAuth2ParameterNames.STATE);
    if (StringUtils.isEmpty(state)) {
      logger.error(Messages.get("log.authentication.feishu.login_missing_state"));
      throw oauth2Error(INVALID_STATE_PARAMETER_ERROR_CODE);
    }
    if (!authorizationRequest.getState().equals(state)) {
      logger.error(Messages.get("log.authentication.feishu.login_state_mismatch"));
      throw oauth2Error(INVALID_STATE_PARAMETER_ERROR_CODE);
    }
    RegisteredIdentityProviderClient<FeiShuIdentityProviderOAuth2Config> provider =
        getRegisteredIdentityProviderClient(providerCode);
    String providerId = String.valueOf(provider.getId());
    FeiShuIdentityProviderOAuth2Config config = provider.getConfig();
    if (Objects.isNull(config)) {
      logger.error(Messages.get("log.authentication.feishu.login_missing_config"));
      throw oauth2Error(INVALID_IDP_CONFIG);
    }

    String accessToken = getAccessToken(config, code, provider.getCode());
    JsonNode userInfo = getUserInfo(accessToken);
    String openId = JsonUtils.getNodeAsString(userInfo, OPEN_ID, null);
    if (StringUtils.isBlank(openId)) {
      logger.error(Messages.get("log.authentication.feishu.login_missing_open_id"));
      throw oauth2Error(GET_USERINFO_ERROR_CODE);
    }
    IdentityProviderUserDetails identityProviderUserDetails =
        IdentityProviderUserDetails.builder()
            .openId(openId)
            .unionId(JsonUtils.getNodeAsString(userInfo, "union_id", null))
            .email(JsonUtils.getNodeAsString(userInfo, "email", null))
            .mobile(JsonUtils.getNodeAsString(userInfo, "mobile", null))
            .nickName(JsonUtils.getNodeAsString(userInfo, "name", null))
            .avatarUrl(JsonUtils.getNodeAsString(userInfo, "avatar_url", null))
            .providerType(FEISHU_OAUTH)
            .providerCode(providerCode)
            .providerId(providerId)
            .build();
    return attemptAuthentication(request, response, identityProviderUserDetails);
  }

  private String getAccessToken(
      FeiShuIdentityProviderOAuth2Config config, String code, String providerCode) {
    MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
    form.add(CLIENT_ID, config.getAppId());
    form.add(CLIENT_SECRET, config.getAppSecret());
    form.add(OAuth2ParameterNames.CODE, code);
    form.add(OAuth2ParameterNames.REDIRECT_URI, getLoginUrl(providerCode));
    form.add(OAuth2ParameterNames.GRANT_TYPE, AuthorizationGrantType.AUTHORIZATION_CODE.getValue());
    String tokenResponse =
        restClient
            .post()
            .uri(ACCESS_TOKEN)
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(form)
            .retrieve()
            .body(String.class);
    JsonNode token = JsonUtils.readTree(tokenResponse);
    String accessToken =
        token == null ? null : JsonUtils.getNodeAsString(token, "access_token", null);
    if (StringUtils.isBlank(accessToken)) {
      logger.error(Messages.get("log.authentication.feishu.login_missing_access_token"));
      throw oauth2Error(GET_USERINFO_ERROR_CODE);
    }
    return accessToken;
  }

  private JsonNode getUserInfo(String accessToken) {
    String userResponse =
        restClient
            .get()
            .uri(USER_INFO)
            .headers(headers -> headers.set(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
            .retrieve()
            .body(String.class);
    JsonNode userInfo = JsonUtils.readTree(userResponse);
    if (userInfo == null) {
      logger.error(Messages.get("log.authentication.feishu.login_empty_user_info"));
      throw oauth2Error(GET_USERINFO_ERROR_CODE);
    }
    return userInfo;
  }

  private OAuth2AuthenticationException oauth2Error(String errorCode) {
    OAuth2Error oauth2Error = new OAuth2Error(errorCode);
    return new OAuth2AuthenticationException(oauth2Error, oauth2Error.toString());
  }

  public static String getLoginUrl(String providerId) {
    String url =
        ContextService.getPortalPublicBaseUrl()
            + FEISHU_OAUTH.getLoginPathPrefix()
            + "/"
            + providerId;
    return HttpUrlUtils.format(url);
  }

  public static RequestMatcher getRequestMatcher() {
    return REQUEST_MATCHER;
  }
}
