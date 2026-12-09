package cn.tolim.brainid.protocol.core;

import static cn.tolim.brainid.support.security.savedredirect.RedirectCache.BRAINID_SECURITY_SAVED_REDIRECT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import cn.tolim.brainid.support.web.useragent.UserAgentParser;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.InsufficientAuthenticationException;

class UnauthorizedAuthenticationEntryPointTest {

  @Test
  void writesJsonResponseForApiRequest() throws Exception {
    UnauthorizedAuthenticationEntryPoint entryPoint =
        new UnauthorizedAuthenticationEntryPoint(mock(UserAgentParser.class));
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/resource");
    request.addHeader("Accept", "application/json");
    MockHttpServletResponse response = new MockHttpServletResponse();

    entryPoint.commence(
        request, response, new InsufficientAuthenticationException("auth required"));

    assertThat(response.getStatus()).isEqualTo(401);
    assertThat(response.getContentAsString())
        .contains("\"status\":\"401\"")
        .contains("auth required");
    assertThat(request.getSession().getAttribute(BRAINID_SECURITY_SAVED_REDIRECT)).isNotNull();
  }
}
