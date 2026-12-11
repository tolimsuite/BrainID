package cn.tolim.brainid.communal.i18n;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.validation.ValidationHelp;
import jakarta.validation.constraints.NotNull;
import java.util.Locale;
import java.util.ResourceBundle;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

class MessagesTest {

  @AfterEach
  void resetLocale() {
    LocaleContextHolder.resetLocaleContext();
  }

  @Test
  void bundlesShareTheSameKeys() {
    ResourceBundle.Control control =
        ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES);
    ResourceBundle zh =
        ResourceBundle.getBundle(
            Messages.BASE_NAME,
            Locale.SIMPLIFIED_CHINESE,
            Messages.class.getClassLoader(),
            control);
    ResourceBundle en =
        ResourceBundle.getBundle(
            Messages.BASE_NAME, Locale.ENGLISH, Messages.class.getClassLoader(), control);

    assertThat(en.keySet()).containsExactlyInAnyOrderElementsOf(zh.keySet());
  }

  @Test
  void resolvesLocalizedMessagesWithArguments() {
    assertThat(
            Messages.get(
                Locale.SIMPLIFIED_CHINESE, "log.communal.handler.request_rejected", 403))
        .isEqualTo("请求被拒绝，状态码 403");
    assertThat(Messages.get(Locale.ENGLISH, "log.communal.handler.request_rejected", 403))
        .isEqualTo("Request rejected with status 403");
  }

  @Test
  void fallsBackToTheDefaultBundleForUnsupportedLocales() {
    assertThat(Messages.get(Locale.FRENCH, "log.communal.handler.access_denied")).isEqualTo("访问被拒绝");
  }

  @Test
  void fallsBackToTheKeyWhenMissing() {
    assertThat(Messages.get(Locale.ENGLISH, "missing.message.key")).isEqualTo("missing.message.key");
  }

  @Test
  void resolvesValidationAnnotationKeysForStandaloneValidators() {
    LocaleContextHolder.setLocale(Locale.ENGLISH);

    ValidationHelp.ValidationResult<Sample> result =
        ValidationHelp.validateEntity(new Sample());

    assertThat(result.getErrorMsg()).containsEntry("password", "Password is required");
  }

  static class Sample {

    @NotNull(message = "{validation.communal.mail_provider.password.required}")
    private String password;
  }
}
