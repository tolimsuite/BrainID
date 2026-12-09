package cn.tolim.brainid.core.setting;

import static org.springframework.util.ResourceUtils.CLASSPATH_URL_PREFIX;

import cn.tolim.brainid.communal.constant.SettingConstants;

public final class MessageSettingConstants {

  public static final String MESSAGE_SETTING_PREFIX = "message.setting.";

  public static final String MESSAGE_PROVIDER_EMAIL = MESSAGE_SETTING_PREFIX + "email_provider";

  public static final String MESSAGE_SMS_PROVIDER = MESSAGE_SETTING_PREFIX + "sms_provider";

  public static final String MAIL_CONTENT_PATH = CLASSPATH_URL_PREFIX + "mail/content/";

  public static final String SETTING_EMAIL_CACHE_NAME =
      SettingConstants.SETTING_CACHE_NAME + ":email";

  public static final String SETTING_EMAIL_TEMPLATE_CACHE_NAME =
      SETTING_EMAIL_CACHE_NAME + ":template";

  public static final String SETTING_EMAIL_PROVIDER_CACHE_NAME =
      SETTING_EMAIL_CACHE_NAME + ":provider";

  public static final String SETTING_SMS_PROVIDER_CACHE_NAME =
      SettingConstants.SETTING_CACHE_NAME + ":sms:provider";

  public static final String SETTING_SMS_TEMPLATE_CACHE_NAME =
      SettingConstants.SETTING_CACHE_NAME + "sms:template";
}
