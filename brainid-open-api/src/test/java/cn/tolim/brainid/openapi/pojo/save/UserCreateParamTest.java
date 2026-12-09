package cn.tolim.brainid.openapi.pojo.save;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.communal.enums.MessageNoticeChannel;
import cn.tolim.brainid.support.util.JsonUtils;
import org.junit.jupiter.api.Test;

class UserCreateParamTest {

  @Test
  void deserializesNoticeChannelsFromCodes() {
    String json =
        """
        {
          "username": "alice",
          "password": "secret",
          "passwordInitializeConfig": {
            "noticeChannels": ["mail", "sms"]
          }
        }
        """;

    UserCreateParam param = JsonUtils.readValue(json, UserCreateParam.class);

    assertThat(param.getPasswordInitializeConfig().getNoticeChannels())
        .containsExactly(MessageNoticeChannel.MAIL, MessageNoticeChannel.SMS);
  }
}
