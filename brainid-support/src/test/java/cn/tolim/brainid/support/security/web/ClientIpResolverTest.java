package cn.tolim.brainid.support.security.web;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class ClientIpResolverTest {

  private final SupportProperties properties = new SupportProperties();
  private final ClientIpResolver resolver = new ClientIpResolver(properties);

  @Test
  void resolvesForwardedClientThroughLoopbackProxy() {
    MockHttpServletRequest request = request("127.0.0.1");
    request.addHeader("X-Forwarded-For", "203.0.113.10, 127.0.0.1");

    assertThat(resolver.resolve(request)).isEqualTo("203.0.113.10");
  }

  @Test
  void ignoresForwardedHeadersFromUntrustedPeers() {
    MockHttpServletRequest request = request("198.51.100.20");
    request.addHeader("X-Forwarded-For", "203.0.113.10");
    request.addHeader("X-Real-IP", "203.0.113.10");
    request.addHeader("x-original-forwarded-for", "203.0.113.10");

    assertThat(resolver.resolve(request)).isEqualTo("198.51.100.20");
  }

  @Test
  void skipsConfiguredTrustedProxiesFromRightToLeft() {
    properties.getServer().setTrustedProxyCidrs(List.of("10.0.0.0/8"));
    ClientIpResolver configuredResolver = new ClientIpResolver(properties);
    MockHttpServletRequest request = request("127.0.0.1");
    request.addHeader("X-Forwarded-For", "198.51.100.7, 203.0.113.10, 10.1.2.3");

    assertThat(configuredResolver.resolve(request)).isEqualTo("203.0.113.10");
  }


  @Test
  void resolvesRawForwardedHeaderThroughForwardedHeaderWrapper() {
    MockHttpServletRequest original = request("127.0.0.1");
    original.addHeader("X-Forwarded-For", "203.0.113.10, 127.0.0.1");
    HttpServletRequest wrapped =
        new HttpServletRequestWrapper(original) {
          @Override
          public String getRemoteAddr() {
            return "203.0.113.10";
          }

          @Override
          public String getHeader(String name) {
            return "X-Forwarded-For".equalsIgnoreCase(name) ? null : super.getHeader(name);
          }

          @Override
          public Enumeration<String> getHeaders(String name) {
            return "X-Forwarded-For".equalsIgnoreCase(name)
                ? Collections.emptyEnumeration()
                : super.getHeaders(name);
          }
        };

    assertThat(resolver.resolve(wrapped)).isEqualTo("203.0.113.10");
  }

  private MockHttpServletRequest request(String remoteAddress) {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setRemoteAddr(remoteAddress);
    return request;
  }
}
