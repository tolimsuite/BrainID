package cn.tolim.brainid.core.web.frontend;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class FrontendCacheFilterTest {

  private final FrontendCacheFilter filter = new FrontendCacheFilter();

  @Test
  void marksExtensionlessFrontendRoutesAsNoCache() throws Exception {
    MockHttpServletResponse response = get("/account/profile");

    assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-cache");
  }

  @Test
  void marksIndexHtmlAsNoCache() throws Exception {
    MockHttpServletResponse response = get("/index.html");

    assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-cache");
  }

  @Test
  void cachesHashedJavaScriptImmutably() throws Exception {
    MockHttpServletResponse response = get("/umi.12345678.js");

    assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL))
        .contains("max-age=31536000")
        .contains("immutable");
  }

  @Test
  void cachesHashedAsyncChunkImmutably() throws Exception {
    MockHttpServletResponse response = get("/p__routes.12345678.async.js");

    assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL))
        .contains("max-age=31536000")
        .contains("immutable");
  }

  @Test
  void revalidatesNonHashedStaticAssets() throws Exception {
    MockHttpServletResponse response = get("/ui-assets/BrainID.svg");

    assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-cache");
  }

  @Test
  void doesNotAddCacheHeadersToApiResponses() throws Exception {
    MockHttpServletResponse response = get("/apis/brainid.tolim.cn/v1/session/current_status");

    assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isNull();
  }

  @Test
  void doesNotAddCacheHeadersToActuatorResponses() throws Exception {
    MockHttpServletResponse response = get("/actuator/metrics");

    assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isNull();
  }

  private MockHttpServletResponse get(String path) throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
    MockHttpServletResponse response = new MockHttpServletResponse();
    filter.doFilter(request, response, new MockFilterChain());
    return response;
  }
}
