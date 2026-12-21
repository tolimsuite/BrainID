package cn.tolim.brainid.core.security.session;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.session.web.http.CookieSerializer.CookieValue;

class BrainIdSessionCookieSerializerTest {

  private static final String NAME = "__Secure-Session-Cookie-44wiygwj";

  private final BrainIdSessionCookieSerializer auth = serializer("auth");
  private final BrainIdSessionCookieSerializer portal = serializer("portal");

  private BrainIdSessionCookieSerializer serializer(String slot) {
    return new BrainIdSessionCookieSerializer(
        slot, NAME, ".slainc.cn", "None", true, true);
  }

  @Test
  void mergesApplicationSlotsAndSetsCookieAttributes() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();
    auth.writeCookieValue(new CookieValue(request, response, "auth-session"));

    String header = response.getHeader("Set-Cookie");
    assertThat(header)
        .contains(NAME + "=v1.")
        .contains("Path=/")
        .contains("Domain=.slainc.cn")
        .contains("Secure")
        .contains("HttpOnly")
        .contains("SameSite=None");

    request.setCookies(new Cookie(NAME, cookieValue(header)));
    MockHttpServletResponse second = new MockHttpServletResponse();
    portal.writeCookieValue(new CookieValue(request, second, "portal-session"));

    MockHttpServletRequest both = new MockHttpServletRequest();
    both.setCookies(new Cookie(NAME, cookieValue(second.getHeader("Set-Cookie"))));
    assertThat(auth.readCookieValues(both)).containsExactly("auth-session");
    assertThat(portal.readCookieValues(both)).containsExactly("portal-session");
  }

  @Test
  void removingOneSlotKeepsOtherApplicationsSignedIn() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();
    auth.writeCookieValue(new CookieValue(request, response, "auth-session"));
    request.setCookies(new Cookie(NAME, cookieValue(response.getHeader("Set-Cookie"))));
    MockHttpServletResponse second = new MockHttpServletResponse();
    portal.writeCookieValue(new CookieValue(request, second, "portal-session"));
    request.setCookies(new Cookie(NAME, cookieValue(second.getHeader("Set-Cookie"))));
    MockHttpServletResponse logout = new MockHttpServletResponse();
    portal.writeCookieValue(new CookieValue(request, logout, ""));
    assertThat(logout.getHeader("Set-Cookie")).doesNotContain("Max-Age=0");

    MockHttpServletRequest after = new MockHttpServletRequest();
    after.setCookies(new Cookie(NAME, cookieValue(logout.getHeader("Set-Cookie"))));
    assertThat(auth.readCookieValues(after)).containsExactly("auth-session");
    assertThat(portal.readCookieValues(after)).isEmpty();
  }

  @Test
  void lastSlotRemovalExpiresTheCookie() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();
    auth.writeCookieValue(new CookieValue(request, response, "auth-session"));
    request.setCookies(new Cookie(NAME, cookieValue(response.getHeader("Set-Cookie"))));
    MockHttpServletResponse logout = new MockHttpServletResponse();
    auth.writeCookieValue(new CookieValue(request, logout, ""));

    assertThat(logout.getHeader("Set-Cookie")).contains("Max-Age=0").contains("=;").contains("Domain=.slainc.cn");
  }

  @Test
  void acceptsRawSessionIdUsedByBackChannelLogout() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setCookies(new Cookie(NAME, "raw-session-id"));
    assertThat(portal.readCookieValues(request)).containsExactly("raw-session-id");
  }

  @Test
  void ignoresCorruptSlotValues() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setCookies(new Cookie(NAME, "v1.not-base64"));
    assertThat(portal.readCookieValues(request)).isEmpty();
  }

  private static String cookieValue(String header) {
    String prefix = NAME + "=";
    int start = header.indexOf(prefix) + prefix.length();
    return header.substring(start, header.indexOf(';', start));
  }
}
