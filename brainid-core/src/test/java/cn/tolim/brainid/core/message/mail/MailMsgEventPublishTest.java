package cn.tolim.brainid.core.message.mail;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.communal.enums.Language;
import cn.tolim.brainid.communal.message.mail.MailProviderConfig;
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
}
