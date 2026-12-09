package cn.tolim.brainid.identitysource.feishu.domain.request;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.support.util.JsonUtils;
import org.junit.jupiter.api.Test;

class GetAccessTokenRequestTest {

  @Test
  void serializesFeishuFieldNames() {
    String json = JsonUtils.writeValueAsString(new GetAccessTokenRequest("app-id", "app-secret"));

    assertThat(json).contains("\"app_id\":\"app-id\"");
    assertThat(json).contains("\"app_secret\":\"app-secret\"");
  }
}
