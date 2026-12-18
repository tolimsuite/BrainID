package cn.tolim.brainid.identitysource.feishu.client;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class FeiShuClientTest {

  @Test
  void prefersEnterpriseEmailOverEmail() {
    assertThat(FeiShuClient.selectPreferredEmail("work@example.com", "enterprise@example.com"))
        .isEqualTo("enterprise@example.com");
  }

  @Test
  void fallsBackToEmailWhenEnterpriseEmailIsMissing() {
    assertThat(FeiShuClient.selectPreferredEmail("work@example.com", null))
        .isEqualTo("work@example.com");
    assertThat(FeiShuClient.selectPreferredEmail("work@example.com", "  "))
        .isEqualTo("work@example.com");
  }

  @Test
  void returnsNullWhenNoEmailIsAvailable() {
    assertThat(FeiShuClient.selectPreferredEmail(null, null)).isNull();
  }
}
