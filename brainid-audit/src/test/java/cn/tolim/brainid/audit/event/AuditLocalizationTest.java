package cn.tolim.brainid.audit.event;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.audit.event.type.EventType;
import java.util.Locale;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

class AuditLocalizationTest {

  @AfterEach
  void resetLocale() {
    LocaleContextHolder.resetLocaleContext();
  }

  @Test
  void localizesAllAuditDictionaryAndListLabels() {
    LocaleContextHolder.setLocale(Locale.SIMPLIFIED_CHINESE);

    for (EventType eventType : EventType.values()) {
      assertThat(AuditLocalization.eventTypeName(eventType.getCode()))
          .doesNotStartWith("display.");
      assertThat(AuditLocalization.resourceName(eventType.getResource()))
          .doesNotStartWith("display.");
    }
    for (TargetType targetType : TargetType.values()) {
      assertThat(targetType.getDesc()).doesNotStartWith("display.");
    }
    for (EventStatus eventStatus : EventStatus.values()) {
      assertThat(eventStatus.getDesc()).doesNotStartWith("display.");
    }

    assertThat(AuditLocalization.eventTypeName(EventType.LOGIN_PORTAL.getCode()))
        .isEqualTo("登录门户");
    assertThat(AuditLocalization.resourceName(MgtResource.AUTHENTICATION_RESOURCE))
        .isEqualTo("认证管理");
    assertThat(TargetType.MAIL_TEMPLATE.getDesc()).isEqualTo("邮件模板");
    assertThat(EventStatus.SUCCESS.getDesc()).isEqualTo("成功");
  }

  @Test
  void keepsEnglishLabelsForEnglishLocale() {
    LocaleContextHolder.setLocale(Locale.ENGLISH);

    assertThat(AuditLocalization.eventTypeName(EventType.LOGIN_PORTAL.getCode()))
        .isEqualTo("Sign in to portal");
    assertThat(AuditLocalization.resourceName(MgtResource.AUTHENTICATION_RESOURCE))
        .isEqualTo("Authentication management");
    assertThat(TargetType.MAIL_TEMPLATE.getDesc()).isEqualTo("Mail template");
    assertThat(EventStatus.SUCCESS.getDesc()).isEqualTo("Success");
  }
}
