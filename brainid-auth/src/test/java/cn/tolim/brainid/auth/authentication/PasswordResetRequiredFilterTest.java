package cn.tolim.brainid.auth.authentication;

import static cn.tolim.brainid.communal.constant.ProtocolConstants.OidcEndpointConstants.DEVICE_AUTHORIZATION_ENDPOINT;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.OidcEndpointConstants.DEVICE_VERIFICATION_ENDPOINT;
import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.support.constant.BrainIdConstants;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.SavedRequest;

class PasswordResetRequiredFilterTest {

  private final PasswordResetRequiredFilter filter = new PasswordResetRequiredFilter();

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void redirectsAuthorizeRequestsWhenPasswordResetIsRequired() throws Exception {
    authenticate(true);
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/oauth2/authorize");
    request.getSession();
    MockHttpServletResponse response = new MockHttpServletResponse();
    AtomicBoolean chainCalled = new AtomicBoolean(false);

    filter.doFilter(request, response, (req, res) -> chainCalled.set(true));

    assertThat(response.getRedirectedUrl()).isEqualTo("/reset-password");
    assertThat(chainCalled).isFalse();
    SavedRequest savedRequest = new HttpSessionRequestCache().getRequest(request, response);
    assertThat(savedRequest).isNotNull();
    assertThat(savedRequest.getRedirectUrl()).contains("/oauth2/authorize");
  }

  @Test
  void letsAuthorizeRequestsThroughWhenPasswordResetIsNotRequired() throws Exception {
    authenticate(false);
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/oauth2/authorize");
    MockHttpServletResponse response = new MockHttpServletResponse();
    AtomicBoolean chainCalled = new AtomicBoolean(false);

    filter.doFilter(request, response, (req, res) -> chainCalled.set(true));

    assertThat(chainCalled).isTrue();
  }

  @Test
  void ignoresRequestsOutsideTheAuthorizeEndpoints() throws Exception {
    authenticate(true);
    MockHttpServletRequest request =
        new MockHttpServletRequest(
            "GET", BrainIdConstants.API_PATH + "/session/current_status");
    MockHttpServletResponse response = new MockHttpServletResponse();
    AtomicBoolean chainCalled = new AtomicBoolean(false);

    filter.doFilter(request, response, (req, res) -> chainCalled.set(true));

    assertThat(chainCalled).isTrue();
  }

  @Test
  void redirectsDeviceRequestsWhenPasswordResetIsRequired() throws Exception {
    authenticate(true);
    List<String[]> deviceRequests =
        List.of(
            new String[] {"POST", DEVICE_AUTHORIZATION_ENDPOINT.replace("{appCode}", "app")},
            new String[] {"GET", DEVICE_VERIFICATION_ENDPOINT.replace("{appCode}", "app")},
            new String[] {"POST", DEVICE_VERIFICATION_ENDPOINT.replace("{appCode}", "app")},
            new String[] {"POST", "/oauth2/device_authorization"},
            new String[] {"GET", "/oauth2/device_verification"},
            new String[] {"POST", "/oauth2/device_verification"});

    for (String[] deviceRequest : deviceRequests) {
      MockHttpServletRequest request = new MockHttpServletRequest(deviceRequest[0], deviceRequest[1]);
      request.getSession();
      MockHttpServletResponse response = new MockHttpServletResponse();
      AtomicBoolean chainCalled = new AtomicBoolean(false);

      filter.doFilter(request, response, (req, res) -> chainCalled.set(true));

      assertThat(response.getRedirectedUrl()).isEqualTo("/reset-password");
      assertThat(chainCalled).isFalse();
    }
  }

  @Test
  void letsDeviceRequestsThroughWhenPasswordResetIsNotRequired() throws Exception {
    authenticate(false);
    MockHttpServletRequest request =
        new MockHttpServletRequest(
            "POST", DEVICE_AUTHORIZATION_ENDPOINT.replace("{appCode}", "app"));
    MockHttpServletResponse response = new MockHttpServletResponse();
    AtomicBoolean chainCalled = new AtomicBoolean(false);

    filter.doFilter(request, response, (req, res) -> chainCalled.set(true));

    assertThat(chainCalled).isTrue();
  }

  private static void authenticate(boolean needChangePassword) {
    UserDetails userDetails =
        new UserDetails(
            "user-1", "alice", "", UserType.USER, true, true, true, true, List.of());
    userDetails.setNeedChangePassword(needChangePassword);
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(
                userDetails, null, userDetails.getAuthorities()));
  }
}
