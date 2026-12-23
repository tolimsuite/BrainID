pub const MESSAGE_SETTING_PREFIX: &str = "message.setting.";
pub const MESSAGE_PROVIDER_EMAIL: &str = "message.setting.email_provider";
pub const MESSAGE_SMS_PROVIDER: &str = "message.setting.sms_provider";
pub const MAIL_CONTENT_PATH: &str = "classpath:mail/content/";
pub const SETTING_EMAIL_CACHE_NAME: &str = "setting:email";
pub const SETTING_EMAIL_TEMPLATE_CACHE_NAME: &str = "setting:email:template";
pub const SETTING_EMAIL_PROVIDER_CACHE_NAME: &str = "setting:email:provider";
pub const SETTING_SMS_PROVIDER_CACHE_NAME: &str = "setting:sms:provider";
pub const SETTING_SMS_TEMPLATE_CACHE_NAME: &str = "settingsms:template";

#[cfg(test)]
mod tests {
    use brainid_communal::constant::setting_constants::SETTING_CACHE_NAME;

    use super::*;

    #[test]
    fn message_setting_names_match_the_legacy_values() {
        assert_eq!(MESSAGE_PROVIDER_EMAIL, "message.setting.email_provider");
        assert_eq!(MESSAGE_SMS_PROVIDER, "message.setting.sms_provider");
        assert_eq!(MAIL_CONTENT_PATH, "classpath:mail/content/");
        assert_eq!(
            SETTING_EMAIL_CACHE_NAME,
            format!("{SETTING_CACHE_NAME}:email")
        );
        assert_eq!(
            SETTING_EMAIL_TEMPLATE_CACHE_NAME,
            format!("{SETTING_CACHE_NAME}:email:template")
        );
        assert_eq!(
            SETTING_EMAIL_PROVIDER_CACHE_NAME,
            format!("{SETTING_CACHE_NAME}:email:provider")
        );
        assert_eq!(
            SETTING_SMS_PROVIDER_CACHE_NAME,
            format!("{SETTING_CACHE_NAME}:sms:provider")
        );
        assert_eq!(SETTING_SMS_TEMPLATE_CACHE_NAME, "settingsms:template");
    }
}
