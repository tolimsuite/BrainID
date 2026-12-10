package cn.tolim.brainid.portal.authentication;

import static cn.tolim.brainid.support.security.constant.SecurityConstants.FORM_LOGIN;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;

class PortalAuthenticationFailureHandlerTest {

  private final PortalAuthenticationFailureHandler handler =
      new PortalAuthenticationFailureHandler();

  @Test
  void answersBadCredentialsAsJson() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", FORM_LOGIN);
    MockHttpServletResponse response = new MockHttpServletResponse();

    handler.onAuthenticationFailure(request, response, new BadCredentialsException("bad"));

    assertThat(response.getStatus()).isEqualTo(400);
    assertThat(response.getContentAsString()).contains("EX000101");
  }
}
