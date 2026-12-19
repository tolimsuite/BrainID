package cn.tolim.brainid.support.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class IpUtilsTest {

  @Test
  void treatsAnInvalidIpAsExternalInsteadOfThrowing() {
    assertThat(IpUtils.isInternalIp("unknown")).isFalse();
  }

  @Test
  void recognizesPrivateAddressRanges() {
    assertThat(IpUtils.isInternalIp("10.0.0.1")).isTrue();
    assertThat(IpUtils.isInternalIp("172.16.1.1")).isTrue();
    assertThat(IpUtils.isInternalIp("192.168.1.1")).isTrue();
    assertThat(IpUtils.isInternalIp("203.0.113.10")).isFalse();
  }
}
