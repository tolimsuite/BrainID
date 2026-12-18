package cn.tolim.brainid.authentication.feishu.filter;

import static cn.tolim.brainid.authentication.core.IdentityProviderType.FEISHU_OAUTH;
import static cn.tolim.brainid.authentication.core.constant.AuthenticationConstants.AUTHORIZATION_REQUEST_NOT_FOUND_ERROR_CODE;
import static cn.tolim.brainid.authentication.core.constant.AuthenticationConstants.INVALID_CODE_PARAMETER_ERROR_CODE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import cn.tolim.brainid.authentication.core.IdentityProviderAuthenticationService;
import cn.tolim.brainid.authentication.core.client.RegisteredIdentityProviderClientRepository;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.web.client.RestClient;

class FeiShuLoginAuthenticationFilterTest {

  private final RegisteredIdentityProviderClientRepository repository =
      mock(RegisteredIdentityProviderClientRepository.class);
  private final FeiShuLoginAuthenticationFilter filter =
      new FeiShuLoginAuthenticationFilter(
          repository, mock(IdentityProviderAuthenticationService.class), mock(RestClient.class));

  @Test
  void rejectsMissingCode() {
    MockHttpServletRequest request = requestWithAuthorizationRequest();
    request.addParameter("state", "saved-state");
    MockHttpServletResponse response = new MockHttpServletResponse();

    assertThatThrownBy(() -> filter.attemptAuthentication(request, response))
        .isInstanceOfSatisfying(
            OAuth2AuthenticationException.class,
            exception ->
                assertThat(exception.getError().getErrorCode())
                    .isEqualTo(INVALID_CODE_PARAMETER_ERROR_CODE));
    verifyNoInteractions(repository);
  }

  @Test
  void rejectsMissingState() {
    MockHttpServletRequest request = requestWithAuthorizationRequest();
    request.addParameter("code", "authorization-code");
    MockHttpServletResponse response = new MockHttpServletResponse();

    assertThatThrownBy(() -> filter.attemptAuthentication(request, response))
        .isInstanceOfSatisfying(
            OAuth2AuthenticationException.class,
            exception ->
                assertThat(exception.getError().getErrorCode())
                    .isEqualTo(AUTHORIZATION_REQUEST_NOT_FOUND_ERROR_CODE));
    verifyNoInteractions(repository);
  }

  @Test
  void rejectsMismatchedState() {
    MockHttpServletRequest request = requestWithAuthorizationRequest();
    request.addParameter("code", "authorization-code");
    request.addParameter("state", "wrong-state");
    MockHttpServletResponse response = new MockHttpServletResponse();

    assertThatThrownBy(() -> filter.attemptAuthentication(request, response))
        .isInstanceOfSatisfying(
            OAuth2AuthenticationException.class,
            exception ->
                assertThat(exception.getError().getErrorCode())
                    .isEqualTo(AUTHORIZATION_REQUEST_NOT_FOUND_ERROR_CODE));
    verifyNoInteractions(repository);
  }

  private MockHttpServletRequest requestWithAuthorizationRequest() {
    MockHttpServletRequest request =
        new MockHttpServletRequest("GET", FEISHU_OAUTH.getLoginPathPrefix() + "/feishu");
    MockHttpServletResponse response = new MockHttpServletResponse();
    OAuth2AuthorizationRequest authorizationRequest =
        OAuth2AuthorizationRequest.authorizationCode()
            .clientId("app-id")
            .authorizationUri("https://passport.feishu.cn/suite/passport/oauth/authorize")
            .redirectUri(
                "https://sso.example.com" + FEISHU_OAUTH.getLoginPathPrefix() + "/feishu")
            .state("saved-state")
            .build();
    new HttpSessionOAuth2AuthorizationRequestRepository()
        .saveAuthorizationRequest(authorizationRequest, request, response);
    return request;
  }
}
