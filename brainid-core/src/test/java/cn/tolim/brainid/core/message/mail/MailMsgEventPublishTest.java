package cn.tolim.brainid.core.message.mail;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.communal.enums.Language;
import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.communal.message.mail.MailProviderConfig;
import cn.tolim.brainid.support.util.JsonUtils;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MailMsgEventPublishTest {

  @Test
  void usesTheConfiguredMailLanguageWhenNoLanguageIsRequested() {
    MailProviderConfig config = new MailProviderConfig();
    config.setLanguage(Language.EN);
    assertThat(MailMsgEventPublish.resolveLanguage(null, config)).isEqualTo(Language.EN);

    config.setLanguage(Language.ZH);
    assertThat(MailMsgEventPublish.resolveLanguage(null, config)).isEqualTo(Language.ZH);
  }

  @Test
  void preservesAnExplicitlyRequestedLanguage() {
    MailProviderConfig config = new MailProviderConfig();
    config.setLanguage(Language.ZH);

    assertThat(MailMsgEventPublish.resolveLanguage(Language.EN, config)).isEqualTo(Language.EN);
  }

  @Test
  void defaultsToChineseForLegacyMailConfigWithoutLanguage() {
    assertThat(MailMsgEventPublish.resolveLanguage(null, new MailProviderConfig()))
        .isEqualTo(Language.ZH);
  }

  @Test
  void roundTripsTheRabbitMqMailPayload() {
    MailMsgEvent message =
        new MailMsgEvent(
            MailType.LOGIN,
            "alice@example.com",
            Map.of("verify_code", "123456", "expire_time", 5),
            Language.ZH);

    String payload = JsonUtils.writeValueAsString(message);

    assertThat(JsonUtils.readValue(payload, MailMsgEvent.class)).isEqualTo(message);
  }
}
