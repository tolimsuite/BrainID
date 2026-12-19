package cn.tolim.brainid.support.security.authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import cn.tolim.brainid.support.geo.GeoLocation;
import cn.tolim.brainid.support.security.web.ClientIpResolver;
import cn.tolim.brainid.support.geo.GeoLocationParser;
import cn.tolim.brainid.support.web.useragent.UserAgent;
import cn.tolim.brainid.support.web.useragent.UserAgentParser;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class WebAuthenticationDetailsSourceTest {

  @Test
  void buildsDetailsWithUserAgentAndGeoLocation() {
    UserAgent userAgent = new UserAgent();
    userAgent.setBrowser("Chrome");
    GeoLocation geoLocation = GeoLocation.builder().ip("203.0.113.10").countryCode("CN").build();
    UserAgentParser userAgentParser = mock(UserAgentParser.class);
    when(userAgentParser.getUserAgent(org.mockito.ArgumentMatchers.any())).thenReturn(userAgent);
    GeoLocationParser geoLocationParser = mock(GeoLocationParser.class);
    when(geoLocationParser.getGeoLocation("203.0.113.10")).thenReturn(geoLocation);
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setRemoteAddr("203.0.113.10");

    WebAuthenticationDetails details =
        new WebAuthenticationDetailsSource(
                geoLocationParser, userAgentParser, new ClientIpResolver(new SupportProperties()))
            .buildDetails(request);

    assertThat(details.getUserAgent()).isSameAs(userAgent);
    assertThat(details.getGeoLocation()).isSameAs(geoLocation);
    assertThat(details.getAuthenticationTime()).isNotNull();
  }

  @Test
  void resolvesGeoLocationFromTheForwardedClientIp() {
    UserAgent userAgent = new UserAgent();
    GeoLocation geoLocation = GeoLocation.builder().ip("203.0.113.10").build();
    UserAgentParser userAgentParser = mock(UserAgentParser.class);
    GeoLocationParser geoLocationParser = mock(GeoLocationParser.class);
    when(geoLocationParser.getGeoLocation("203.0.113.10")).thenReturn(geoLocation);
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setRemoteAddr("127.0.0.1");
    request.addHeader("X-Forwarded-For", "203.0.113.10, 127.0.0.1");

    WebAuthenticationDetails details =
        new WebAuthenticationDetailsSource(
                geoLocationParser, userAgentParser, new ClientIpResolver(new SupportProperties()))
            .buildDetails(request);

    assertThat(details.getGeoLocation()).isSameAs(geoLocation);
  }
}
