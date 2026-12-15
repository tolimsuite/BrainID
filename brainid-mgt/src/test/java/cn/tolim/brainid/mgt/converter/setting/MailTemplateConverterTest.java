package cn.tolim.brainid.mgt.converter.setting;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.communal.enums.Language;
import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.mgt.pojo.result.setting.EmailTemplateListResult;
import cn.tolim.brainid.mgt.pojo.result.setting.EmailTemplateResult;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

class MailTemplateConverterTest {

  private final MailTemplateConverter converter = new MailTemplateConverter();

  @AfterEach
  void resetLocale() {
    LocaleContextHolder.resetLocaleContext();
  }

  @Test
  void usesCurrentUiLanguageForDefaultTemplateNamesContentAndDetail() {
    LocaleContextHolder.setLocale(Locale.SIMPLIFIED_CHINESE);
    List<EmailTemplateListResult> list =
        converter.mailTemplateTypeConvertToEmailTemplateListResult(
            List.of(MailType.BIND_EMAIL), List.of());

    assertThat(list).hasSize(1);
    assertThat(list.get(0).getName()).isEqualTo("绑定邮箱");
    assertThat(list.get(0).getDescription()).isEqualTo("用户绑定邮箱时发送。");

    EmailTemplateResult detail =
        converter.mailTemplateTypeConvertToEmailTemplateDetailResult(MailType.BIND_EMAIL);
    assertThat(detail.getDesc()).isEqualTo("用户绑定邮箱时发送。");
    assertThat(detail.getSubject()).isEqualTo(MailType.BIND_EMAIL.getSubject(Language.ZH));
    assertThat(detail.getSender()).isEqualTo(MailType.BIND_EMAIL.getSender(Language.ZH));

    LocaleContextHolder.setLocale(Locale.ENGLISH);
    EmailTemplateResult englishDetail =
        converter.mailTemplateTypeConvertToEmailTemplateDetailResult(MailType.BIND_EMAIL);
    assertThat(englishDetail.getSubject()).isEqualTo(MailType.BIND_EMAIL.getSubject(Language.EN));
    assertThat(englishDetail.getSender()).isEqualTo(MailType.BIND_EMAIL.getSender(Language.EN));
  }
}
