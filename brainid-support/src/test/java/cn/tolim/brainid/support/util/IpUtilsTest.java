package cn.tolim.brainid.support.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class IpUtilsTest {

  @Test
  void returnsTheFirstForwardedClientIp() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setRemoteAddr("127.0.0.1");
    request.addHeader("X-Forwarded-For", "203.0.113.10, 172.18.0.1");

    assertThat(IpUtils.getIpAddr(request)).isEqualTo("203.0.113.10");
  }

  @Test
  void trimsTheForwardedClientIp() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader("X-Forwarded-For", " 203.0.113.10 , 172.18.0.1");

    assertThat(IpUtils.getIpAddr(request)).isEqualTo("203.0.113.10");
  }

  @Test
  void prefersTheTrustedXRealIpHeader() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader("X-Real-IP", "198.51.100.7");
    request.addHeader("X-Forwarded-For", "203.0.113.10, 172.18.0.1");

    assertThat(IpUtils.getIpAddr(request)).isEqualTo("198.51.100.7");
  }

  @Test
  void treatsAnInvalidIpAsExternalInsteadOfThrowing() {
    assertThat(IpUtils.isInternalIp("unknown")).isFalse();
  }
}
