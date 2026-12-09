package cn.tolim.brainid.communal.message.mail;

import cn.tolim.brainid.communal.enums.Language;
import java.util.Locale;
import java.util.ResourceBundle;

public final class MailTemplateResources {

  private static final String BASE_NAME = "mail/template/mail-template";

  private MailTemplateResources() {}

  public static String getString(String key, Language language) {
    Locale locale =
        Locale.forLanguageTag(language == null ? Language.EN.getLocale() : language.getLocale());
    return ResourceBundle.getBundle(BASE_NAME, locale).getString(key);
  }
}
