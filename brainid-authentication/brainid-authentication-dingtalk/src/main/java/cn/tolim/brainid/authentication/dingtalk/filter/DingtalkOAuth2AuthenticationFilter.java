package cn.tolim.brainid.authentication.dingtalk.filter;

import static cn.tolim.brainid.authentication.core.IdentityProviderType.DINGTALK_OAUTH;
import static cn.tolim.brainid.authentication.core.constant.AuthenticationConstants.INVALID_CODE_PARAMETER_ERROR_CODE;
import static cn.tolim.brainid.authentication.core.constant.AuthenticationConstants.INVALID_STATE_PARAMETER_ERROR_CODE;
import static cn.tolim.brainid.authentication.core.constant.AuthenticationConstants.PROVIDER_CODE;
import static cn.tolim.brainid.authentication.dingtalk.constant.DingTalkAuthenticationConstants.AUTH_CODE;

import cn.tolim.brainid.authentication.core.IdentityProviderAuthenticationService;
import cn.tolim.brainid.authentication.core.authentication.IdentityProviderUserDetails;
import cn.tolim.brainid.authentication.core.client.RegisteredIdentityProviderClient;
import cn.tolim.brainid.authentication.core.client.RegisteredIdentityProviderClientRepository;
import cn.tolim.brainid.authentication.core.filter.AbstractIdentityProviderAuthenticationProcessingFilter;
import cn.tolim.brainid.authentication.dingtalk.DingTalkIdentityProviderOAuth2Config;
import cn.tolim.brainid.core.context.ContextService;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.util.HttpUrlUtils;
import com.aliyun.dingtalkcontact_1_0.models.GetUserHeaders;
import com.aliyun.dingtalkcontact_1_0.models.GetUserRequest;
import com.aliyun.dingtalkcontact_1_0.models.GetUserResponse;
import com.aliyun.dingtalkcontact_1_0.models.GetUserResponseBody;
import com.aliyun.dingtalkoauth2_1_0.Client;
import com.aliyun.dingtalkoauth2_1_0.models.GetUserTokenRequest;
import com.aliyun.dingtalkoauth2_1_0.models.GetUserTokenResponse;
import com.aliyun.dingtalkoauth2_1_0.models.GetUserTokenResponseBody;
import com.aliyun.teaopenapi.models.Config;
import com.aliyun.teautil.models.RuntimeOptions;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import java.util.Objects;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

@SuppressWarnings("DuplicatedCode")
public class DingtalkOAuth2AuthenticationFilter
    extends AbstractIdentityProviderAuthenticationProcessingFilter {

  private final Logger logger = LoggerFactory.getLogger(DingtalkOAuth2AuthenticationFilter.class);

  public static final String DEFAULT_FILTER_PROCESSES_URI =
      DINGTALK_OAUTH.getLoginPathPrefix() + "/" + "{" + PROVIDER_CODE + "}";

  public static final PathPatternRequestMatcher REQUEST_MATCHER =
      PathPatternRequestMatcher.pathPattern(HttpMethod.GET, DEFAULT_FILTER_PROCESSES_URI);

  public DingtalkOAuth2AuthenticationFilter(
      RegisteredIdentityProviderClientRepository registeredIdentityProviderClientRepository,
      IdentityProviderAuthenticationService identityProviderAuthenticationService) {
    super(
        REQUEST_MATCHER,
        identityProviderAuthenticationService,
        registeredIdentityProviderClientRepository);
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
    String code = request.getParameter(AUTH_CODE);
    if (StringUtils.isEmpty(code)) {
      logger.error(Messages.get("log.authentication.dingtalk.login_missing_code"));
      throw oauth2Error(INVALID_CODE_PARAMETER_ERROR_CODE);
    }
    String state = request.getParameter(OAuth2ParameterNames.STATE);
    if (StringUtils.isEmpty(state)) {
      logger.error(Messages.get("log.authentication.dingtalk.login_missing_state"));
      throw oauth2Error(INVALID_STATE_PARAMETER_ERROR_CODE);
    }
    if (!authorizationRequest.getState().equals(state)) {
      logger.error(Messages.get("log.authentication.dingtalk.login_state_mismatch"));
      throw oauth2Error(INVALID_STATE_PARAMETER_ERROR_CODE);
    }
    RegisteredIdentityProviderClient<DingTalkIdentityProviderOAuth2Config> provider =
        getRegisteredIdentityProviderClient(providerCode);
    String providerId = String.valueOf(provider.getId());
    DingTalkIdentityProviderOAuth2Config config = provider.getConfig();
    if (Objects.isNull(config)) {
      logger.error(Messages.get("log.authentication.dingtalk.login_missing_config"));
      throw oauth2Error(INVALID_IDP_CONFIG);
    }
    String accessToken = getToken(code, config);
    GetUserResponseBody body = getUserInfo(accessToken);
    if (StringUtils.isBlank(body.getOpenId())) {
      logger.error(Messages.get("log.authentication.dingtalk.login_missing_open_id"));
      throw oauth2Error(GET_USERINFO_ERROR_CODE);
    }
    IdentityProviderUserDetails identityProviderUserDetails =
        IdentityProviderUserDetails.builder()
            .openId(body.getOpenId())
            .unionId(body.getUnionId())
            .email(body.getEmail())
            .stateCode(body.getStateCode())
            .mobile(body.getMobile())
            .nickName(body.getNick())
            .avatarUrl(body.getAvatarUrl())
            .providerType(DINGTALK_OAUTH)
            .providerCode(providerCode)
            .providerId(providerId)
            .build();
    return attemptAuthentication(request, response, identityProviderUserDetails);
  }

  public String getToken(String authCode, DingTalkIdentityProviderOAuth2Config config) {
    Config clientConfig = createClientConfig();
    try {
      Client client = new Client(clientConfig);
      GetUserTokenRequest request =
          new GetUserTokenRequest()
              .setClientId(config.getAppKey())
              .setClientSecret(config.getAppSecret())
              .setCode(authCode)
              .setGrantType(AuthorizationGrantType.AUTHORIZATION_CODE.getValue());
      GetUserTokenResponse response = client.getUserToken(request);
      GetUserTokenResponseBody body = response == null ? null : response.getBody();
      String accessToken = body == null ? null : body.getAccessToken();
      if (StringUtils.isBlank(accessToken)) {
        logger.error(Messages.get("log.authentication.dingtalk.login_missing_access_token"));
        throw oauth2Error(GET_USERINFO_ERROR_CODE);
      }
      return accessToken;
    } catch (OAuth2AuthenticationException exception) {
      throw exception;
    } catch (Exception exception) {
      logger.error(
          Messages.get(
              "log.authentication.dingtalk.user_token_failed",
              exception.getClass().getSimpleName()));
      throw oauth2Error(GET_USERINFO_ERROR_CODE);
    }
  }

  private GetUserResponseBody getUserInfo(String accessToken) {
    try {
      Config clientConfig = createClientConfig();
      GetUserHeaders headers = new GetUserHeaders();
      headers.setXAcsDingtalkAccessToken(accessToken);
      com.aliyun.dingtalkcontact_1_0.Client client =
          new com.aliyun.dingtalkcontact_1_0.Client(clientConfig);
      GetUserResponse response =
          client.getUserWithOptions(
              "me", new GetUserRequest(), headers, new RuntimeOptions());
      GetUserResponseBody body = response == null ? null : response.getBody();
      if (body == null) {
        logger.error(Messages.get("log.authentication.dingtalk.login_empty_user_info"));
        throw oauth2Error(GET_USERINFO_ERROR_CODE);
      }
      return body;
    } catch (OAuth2AuthenticationException exception) {
      throw exception;
    } catch (Exception exception) {
      logger.error(
          Messages.get(
              "log.authentication.dingtalk.user_info_failed",
              exception.getClass().getSimpleName()));
      throw oauth2Error(GET_USERINFO_ERROR_CODE);
    }
  }

  private Config createClientConfig() {
    Config config = new Config();
    config.setProtocol("https");
    config.setRegionId("central");
    return config;
  }

  private OAuth2AuthenticationException oauth2Error(String errorCode) {
    OAuth2Error oauth2Error = new OAuth2Error(errorCode);
    return new OAuth2AuthenticationException(oauth2Error, oauth2Error.toString());
  }

  public static String getLoginUrl(String providerId) {
    String url =
        ContextService.getAuthPublicBaseUrl()
            + DINGTALK_OAUTH.getLoginPathPrefix()
            + "/"
            + providerId;
    return HttpUrlUtils.format(url);
  }

  public static RequestMatcher getRequestMatcher() {
    return REQUEST_MATCHER;
  }
}
