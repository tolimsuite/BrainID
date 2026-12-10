package cn.tolim.brainid.support.context;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class ServletContextServiceTest {

  @Test
  void detectsHtmlRequestFromAcceptHeader() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader("Accept", "text/html,application/xhtml+xml");

    assertThat(ServletContextService.isHtmlRequest(request)).isTrue();
  }

  @Test
  void detectsJsonRequestFromAcceptHeader() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader("Accept", "application/json");

    assertThat(ServletContextService.isHtmlRequest(request)).isFalse();
  }

  @Test
  void treatsClientPreferringJsonOverWildcardAsNonHtml() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader("Accept", "application/json, text/plain, */*");

    assertThat(ServletContextService.isHtmlRequest(request)).isFalse();
  }

  @Test
  void treatsWildcardOnlyAsNonHtml() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader("Accept", "*/*");

    assertThat(ServletContextService.isHtmlRequest(request)).isFalse();
  }

  @Test
  void treatsMissingAcceptHeaderAsNonHtml() {
    assertThat(ServletContextService.isHtmlRequest(new MockHttpServletRequest())).isFalse();
  }
}
