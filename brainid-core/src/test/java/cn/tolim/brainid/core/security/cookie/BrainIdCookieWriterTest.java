package cn.tolim.brainid.core.security.cookie;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BrainIdCookieWriterTest {

  @Test
  void masksLoginIdentities() {
    assertThat(BrainIdCookieWriter.maskLoginIdentity("alice@example.com")).isEqualTo("al***@example.com");
    assertThat(BrainIdCookieWriter.maskLoginIdentity("13800138000")).isEqualTo("138****8000");
    assertThat(BrainIdCookieWriter.maskLoginIdentity("parsonbyte")).isEqualTo("p***e");
    assertThat(BrainIdCookieWriter.maskLoginIdentity("")).isEmpty();
  }
}
