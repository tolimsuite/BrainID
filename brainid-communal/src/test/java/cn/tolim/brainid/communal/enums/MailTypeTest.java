package cn.tolim.brainid.communal.enums;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MailTypeTest {

  @Test
  void resolvesLocalizedContentPaths() {
    for (MailType type : MailType.values()) {
      assertThat(type.getContent(Language.ZH)).endsWith("_zh.html");
      assertThat(type.getContent(Language.EN)).endsWith("_en.html");
      assertThat(MailType.class.getClassLoader().getResource(type.getContent(Language.ZH)))
          .isNotNull();
      assertThat(MailType.class.getClassLoader().getResource(type.getContent(Language.EN)))
          .isNotNull();
    }
  }

  @Test
  void resolvesLocalizedSubjectAndSender() {
    for (MailType type : MailType.values()) {
      assertThat(type.getSubject(Language.ZH)).isNotBlank();
      assertThat(type.getSubject(Language.EN)).isNotBlank();
      assertThat(type.getSender(Language.ZH)).isNotBlank();
      assertThat(type.getSender(Language.EN)).isNotBlank();
    }
    assertThat(MailType.BIND_EMAIL.getSubject(Language.EN)).contains("${verify_code}");
    assertThat(MailType.BIND_EMAIL.getSender(Language.EN)).isEqualTo("System account");
  }
}
