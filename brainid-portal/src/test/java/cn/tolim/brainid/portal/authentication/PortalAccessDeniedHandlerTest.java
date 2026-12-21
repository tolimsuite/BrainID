package cn.tolim.brainid.portal.authentication;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;

class PortalAccessDeniedHandlerTest {

  @Test
  void redirectsBrowserRequestsToTheForbiddenPage() throws Exception {
    PortalAccessDeniedHandler handler = new PortalAccessDeniedHandler();
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
    MockHttpServletResponse response = new MockHttpServletResponse();

    handler.handle(request, response, new AccessDeniedException("denied"));

    assertThat(response.getStatus()).isEqualTo(302);
    assertThat(response.getRedirectedUrl()).isEqualTo("/403");
  }

  @Test
  void keepsJsonForbiddenResponsesForApiRequests() throws Exception {
    PortalAccessDeniedHandler handler = new PortalAccessDeniedHandler();
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader("Accept", "application/json, text/plain, */*");
    MockHttpServletResponse response = new MockHttpServletResponse();

    handler.handle(request, response, new AccessDeniedException("denied"));

    assertThat(response.getStatus()).isEqualTo(403);
    assertThat(response.getRedirectedUrl()).isNull();
  }
}
