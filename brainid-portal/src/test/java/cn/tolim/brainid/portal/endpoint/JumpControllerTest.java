package cn.tolim.brainid.portal.endpoint;

import static cn.tolim.brainid.portal.constant.PortalConstants.SAVED_REDIRECT;
import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class JumpControllerTest {

  private final SupportProperties properties = new SupportProperties();

  private final JumpController controller = new JumpController(properties);

  @Test
  void redirectsToTheSavedTargetAndClearsIt() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.getSession().setAttribute(SAVED_REDIRECT, "https://app.example.com/callback");
    MockHttpServletResponse response = new MockHttpServletResponse();

    controller.jump(request, response);

    assertThat(response.getRedirectedUrl()).isEqualTo("https://app.example.com/callback");
    assertThat(request.getSession().getAttribute(SAVED_REDIRECT)).isNull();
  }

  @Test
  void ignoresUnsafeSavedTargets() throws Exception {
    properties.getSecurity().getJump().setDefaultRedirectUrl("http://portal.example.com/");
    properties.getServer().setPortalPublicBaseUrl("http://portal.example.com");
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.getSession().setAttribute(SAVED_REDIRECT, "javascript:alert(1)");
    MockHttpServletResponse response = new MockHttpServletResponse();

    controller.jump(request, response);

    assertThat(response.getRedirectedUrl()).isEqualTo("http://portal.example.com/");
  }

  @Test
  void fallsBackToTheConfiguredDefaultRedirect() throws Exception {
    properties.getSecurity().getJump().setDefaultRedirectUrl("http://portal.example.com/workplace");
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();

    controller.jump(request, response);

    assertThat(response.getRedirectedUrl()).isEqualTo("http://portal.example.com/workplace");
  }

  @Test
  void fallsBackToThePortalBaseUrl() throws Exception {
    properties.getServer().setPortalPublicBaseUrl("http://portal.example.com");
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();

    controller.jump(request, response);

    assertThat(response.getRedirectedUrl()).isEqualTo("http://portal.example.com");
  }

  @Test
  void acceptsInternalPathsAndHttpUrls() {
    assertThat(JumpController.isSafeRedirect("/account?type=bind")).isTrue();
    assertThat(JumpController.isSafeRedirect("https://app.example.com/cb")).isTrue();
  }

  @Test
  void rejectsProtocolRelativeAndNonHttpTargets() {
    assertThat(JumpController.isSafeRedirect("//evil.example.com")).isFalse();
    assertThat(JumpController.isSafeRedirect("javascript:alert(1)")).isFalse();
    assertThat(JumpController.isSafeRedirect("ftp://example.com/file")).isFalse();
    assertThat(JumpController.isSafeRedirect(null)).isFalse();
  }
}
