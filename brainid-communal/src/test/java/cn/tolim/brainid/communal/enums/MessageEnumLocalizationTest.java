package cn.tolim.brainid.communal.enums;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.communal.enums.account.OrganizationType;
import cn.tolim.brainid.communal.enums.app.AppProtocol;
import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceProvider;
import cn.tolim.brainid.communal.message.enums.MailProvider;
import cn.tolim.brainid.communal.message.enums.MailSafetyType;
import cn.tolim.brainid.communal.message.enums.SmsProvider;
import cn.tolim.brainid.communal.storage.enums.StorageProvider;
import java.util.Locale;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

class MessageEnumLocalizationTest {

  @AfterEach
  void resetLocale() {
    LocaleContextHolder.resetLocaleContext();
  }

  @Test
  void localizesMessageTemplateAndProviderLabels() {
    LocaleContextHolder.setLocale(Locale.SIMPLIFIED_CHINESE);

    for (MailType value : MailType.values()) {
      assertThat(value.getName()).doesNotStartWith("display.");
      assertThat(value.getDesc()).doesNotStartWith("display.");
    }
    for (SmsType value : SmsType.values()) {
      assertThat(value.getDesc()).doesNotStartWith("display.");
    }
    for (MailProvider value : MailProvider.values()) {
      assertThat(value.getName()).doesNotStartWith("display.");
    }
    for (SmsProvider value : SmsProvider.values()) {
      assertThat(value.getDesc()).doesNotStartWith("display.");
    }
    for (MailSafetyType value : MailSafetyType.values()) {
      assertThat(value.getDesc()).doesNotStartWith("display.");
    }
    for (MessageCategory value : MessageCategory.values()) {
      assertThat(value.getDesc()).doesNotStartWith("display.");
    }

    assertThat(MailType.BIND_EMAIL.getName()).isEqualTo("绑定邮箱");
    assertThat(MailType.BIND_EMAIL.getDesc()).isEqualTo("用户绑定邮箱时发送。");
    assertThat(SmsType.LOGIN.getDesc()).isEqualTo("登录验证");
    assertThat(MailProvider.ALIYUN.getName()).isEqualTo("阿里邮箱");
    assertThat(SmsProvider.ALIYUN.getDesc()).isEqualTo("阿里云");
    assertThat(MailSafetyType.None.getDesc()).isEqualTo("无");
    assertThat(MessageCategory.CODE.getDesc()).isEqualTo("验证码");
    assertThat(AppProtocol.FORM.getDesc()).isEqualTo("表单代填");
    assertThat(OrganizationType.DEPARTMENT.getDesc()).isEqualTo("部门");
    assertThat(IdentitySourceProvider.DINGTALK.getName()).isEqualTo("钉钉");
    assertThat(IdentitySourceProvider.FEISHU.getDesc()).contains("字节跳动");
    assertThat(StorageProvider.ALIYUN_OSS.getDesc()).isEqualTo("阿里云 OSS");
    assertThat(UserStatus.ENABLED.getDesc()).isEqualTo("启用");
    assertThat(MessageNoticeChannel.MAIL.getDesc()).isEqualTo("邮件");
  }

  @Test
  void keepsEnglishLabelsForEnglishLocale() {
    LocaleContextHolder.setLocale(Locale.ENGLISH);

    assertThat(MailType.BIND_EMAIL.getName()).isEqualTo("Bind email");
    assertThat(MailType.BIND_EMAIL.getDesc())
        .isEqualTo("Sent when a user binds an email address.");
    assertThat(SmsType.LOGIN.getDesc()).isEqualTo("Login verification");
    assertThat(MailProvider.ALIYUN.getName()).isEqualTo("Alibaba Mail");
    assertThat(SmsProvider.ALIYUN.getDesc()).isEqualTo("Alibaba Cloud");
    assertThat(MailSafetyType.None.getDesc()).isEqualTo("None");
    assertThat(MessageCategory.CODE.getDesc()).isEqualTo("Verification code");
    assertThat(AppProtocol.FORM.getDesc()).isEqualTo("Form fill");
    assertThat(OrganizationType.DEPARTMENT.getDesc()).isEqualTo("Department");
    assertThat(IdentitySourceProvider.DINGTALK.getName()).isEqualTo("DingTalk");
    assertThat(StorageProvider.ALIYUN_OSS.getDesc()).isEqualTo("Alibaba Cloud OSS");
    assertThat(UserStatus.ENABLED.getDesc()).isEqualTo("Enabled");
    assertThat(MessageNoticeChannel.MAIL.getDesc()).isEqualTo("Email");
  }
}
