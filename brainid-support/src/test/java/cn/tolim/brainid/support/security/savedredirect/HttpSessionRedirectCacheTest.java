package cn.tolim.brainid.support.security.savedredirect;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class HttpSessionRedirectCacheTest {

  private final HttpSessionRedirectCache redirectCache = new HttpSessionRedirectCache();

  @Test
  void savesRawQueryForRequestRedirect() {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/apps");
    request.setQueryString("state=a%2Fb&next=c+d");
    MockHttpServletResponse response = new MockHttpServletResponse();

    redirectCache.saveRedirect(request, response, RedirectCache.RedirectType.REQUEST);

    assertThat(redirectCache.getRedirect(request, response).getRawQuery())
        .isEqualTo("state=a%2Fb&next=c+d");
  }

  @Test
  void savesAndRemovesRequestRedirect() {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/apps");
    request.setScheme("https");
    request.setServerName("portal.example.com");
    request.setServerPort(443);
    request.addParameter("page", "2");
    MockHttpServletResponse response = new MockHttpServletResponse();

    redirectCache.saveRedirect(request, response, RedirectCache.RedirectType.REQUEST);

    SavedRedirect redirect = redirectCache.getRedirect(request, response);
    assertThat(redirect.getAction()).isEqualTo("/apps");
    assertThat(redirect.getMethod()).isEqualTo("POST");
    assertThat(redirect.getParameters())
        .extracting(SavedRedirect.Parameter::getKey, SavedRedirect.Parameter::getValue)
        .containsExactly(org.assertj.core.groups.Tuple.tuple("page", "2"));

    redirectCache.removeRedirect(request, response);
    assertThat(redirectCache.getRedirect(request, response)).isNull();
  }

  @Test
  void savesParameterRedirect() {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/authorize");
    request.addParameter("redirect_uri", "https://client.example.com/callback?state=abc");
    MockHttpServletResponse response = new MockHttpServletResponse();

    redirectCache.saveRedirect(request, response, RedirectCache.RedirectType.PARAMETER);

    SavedRedirect redirect = redirectCache.getRedirect(request, response);
    assertThat(redirect.getAction()).isEqualTo("https://client.example.com/callback");
    assertThat(redirect.getMethod()).isEqualTo("GET");
    assertThat(redirect.getParameters())
        .extracting(SavedRedirect.Parameter::getKey, SavedRedirect.Parameter::getValue)
        .containsExactly(org.assertj.core.groups.Tuple.tuple("state", "abc"));
  }
}
