package cn.tolim.brainid.auth.endpoint;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import cn.tolim.brainid.support.constant.BrainIdConstants;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class LoginContinueControllerTest {

  @Test
  void redirectsToThePortalWhenNoAuthorizationRequestIsPending() throws Exception {
    LoginContinueController controller =
        new LoginContinueController(supportProperties("https://id.example.com"));
    MockHttpServletRequest request =
        new MockHttpServletRequest("GET", BrainIdConstants.API_PATH + "/login/continue");
    MockHttpServletResponse response = new MockHttpServletResponse();

    controller.continueLogin(request, response);

    assertThat(response.getRedirectedUrl()).isEqualTo("https://id.example.com");
  }

  @Test
  void rejectsTheRequestWhenNoFallbackIsConfigured() throws Exception {
    LoginContinueController controller = new LoginContinueController(supportProperties(""));
    MockHttpServletRequest request =
        new MockHttpServletRequest("GET", BrainIdConstants.API_PATH + "/login/continue");
    MockHttpServletResponse response = new MockHttpServletResponse();

    controller.continueLogin(request, response);

    assertThat(response.getStatus()).isEqualTo(400);
  }

  private static SupportProperties supportProperties(String portalPublicBaseUrl) {
    SupportProperties supportProperties = new SupportProperties();
    supportProperties.getServer().setPortalPublicBaseUrl(portalPublicBaseUrl);
    return supportProperties;
  }
}
