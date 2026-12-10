package cn.tolim.brainid.portal.authentication;

import static cn.tolim.brainid.portal.constant.PortalConstants.SAVED_REDIRECT;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class PortalAuthenticationSuccessHandlerTest {

  @Test
  void savesTheRedirectUriIntoTheSession() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setParameter("redirect_uri", "https://app.example.com/callback");

    PortalAuthenticationSuccessHandler.saveRedirectUri(request);

    assertThat(request.getSession().getAttribute(SAVED_REDIRECT))
        .isEqualTo("https://app.example.com/callback");
  }

  @Test
  void skipsBlankRedirectUris() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setParameter("redirect_uri", " ");

    PortalAuthenticationSuccessHandler.saveRedirectUri(request);

    assertThat(request.getSession(false)).isNull();
  }
}
