use std::fmt;

use brainid_support::enums::BaseEnum;
use brainid_support::i18n::Messages;

pub mod account;
pub mod app;
pub mod authn;
mod country;
pub mod identitysource;

pub use country::Country;

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct EnumParseError {
    enum_name: &'static str,
    value: String,
}

impl EnumParseError {
    pub fn new(enum_name: &'static str, value: &str) -> Self {
        Self {
            enum_name,
            value: value.to_string(),
        }
    }

    pub fn enum_name(&self) -> &'static str {
        self.enum_name
    }

    pub fn value(&self) -> &str {
        &self.value
    }
}

impl fmt::Display for EnumParseError {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        write!(
            formatter,
            "{}: {} = {}",
            Messages::get0("error.communal.enum.type_not_found"),
            self.enum_name,
            self.value
        )
    }
}

impl std::error::Error for EnumParseError {}

enum_with_code! {
    pub enum CheckValidityType {
        Email => "EMAIL",
        Phone => "PHONE",
        Name => "NAME",
        Code => "CODE",
        Username => "USERNAME",
    }
}

enum_with_code! {
    pub enum Language {
        En => "en",
        Zh => "zh",
    }
}

impl Language {
    pub const fn locale(self) -> &'static str {
        self.code_str()
    }
}

impl BaseEnum for Language {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        match self {
            Self::En => "English",
            Self::Zh => "Chinese",
        }
        .to_string()
    }
}

const ZH_MAIL_TEMPLATE: &str =
    include_str!("../../resources/mail/template/mail-template_zh.properties");
const EN_MAIL_TEMPLATE: &str =
    include_str!("../../resources/mail/template/mail-template_en.properties");

enum_with_code! {
    pub enum MailType {
        BindEmail => "bind_email",
        UpdateBindMail => "update_bind_mail",
        ForgetPassword => "forget_password",
        UpdatePassword => "update_password",
        ResetPassword => "reset_password",
        ResetPasswordConfirm => "reset_password_confirm",
        Login => "login",
        Mfa => "mfa",
        PasswordSoonExpiredRemind => "password_soon_expired_remind",
        WelcomeMail => "welcome_mail",
    }
}

impl MailType {
    pub fn name(&self) -> String {
        Messages::get0(&format!("display.mail_type.{}.name", self.code_str()))
    }

    pub fn content(&self, language: Option<Language>) -> String {
        let language = language.unwrap_or(Language::En);
        format!(
            "mail/content/{}_{}.html",
            self.content_name(),
            language.code_str()
        )
    }

    pub fn subject(&self, language: Option<Language>) -> String {
        let language = language.unwrap_or(Language::En);
        mail_template_property(language, &format!("{}.subject", self.code_str()))
            .expect("mail template subject is defined for every mail type")
    }

    pub fn sender(&self, language: Option<Language>) -> String {
        let language = language.unwrap_or(Language::En);
        mail_template_property(language, &format!("{}.sender", self.code_str()))
            .expect("mail template sender is defined for every mail type")
    }

    fn content_name(self) -> &'static str {
        match self {
            Self::BindEmail => "bind-mail-content",
            Self::UpdateBindMail => "update-bind-mail-content",
            Self::ForgetPassword | Self::UpdatePassword => "update-password-content",
            Self::ResetPassword => "reset-password-content",
            Self::ResetPasswordConfirm => "reset-password-confirm-content",
            Self::Login => "login-content",
            Self::Mfa => "mfa-content",
            Self::PasswordSoonExpiredRemind => "password-soon-expired-content",
            Self::WelcomeMail => "welcome-mail-content",
        }
    }

    pub fn template_content(&self, language: Option<Language>) -> &'static str {
        let language = language.unwrap_or(Language::En);
        match (self, language) {
            (Self::BindEmail, Language::Zh) => {
                include_str!("../../resources/mail/content/bind-mail-content_zh.html")
            }
            (Self::BindEmail, Language::En) => {
                include_str!("../../resources/mail/content/bind-mail-content_en.html")
            }
            (Self::UpdateBindMail, Language::Zh) => {
                include_str!("../../resources/mail/content/update-bind-mail-content_zh.html")
            }
            (Self::UpdateBindMail, Language::En) => {
                include_str!("../../resources/mail/content/update-bind-mail-content_en.html")
            }
            (Self::ForgetPassword, Language::Zh) => {
                include_str!("../../resources/mail/content/update-password-content_zh.html")
            }
            (Self::ForgetPassword, Language::En) => {
                include_str!("../../resources/mail/content/update-password-content_en.html")
            }
            (Self::UpdatePassword, Language::Zh) => {
                include_str!("../../resources/mail/content/update-password-content_zh.html")
            }
            (Self::UpdatePassword, Language::En) => {
                include_str!("../../resources/mail/content/update-password-content_en.html")
            }
            (Self::ResetPassword, Language::Zh) => {
                include_str!("../../resources/mail/content/reset-password-content_zh.html")
            }
            (Self::ResetPassword, Language::En) => {
                include_str!("../../resources/mail/content/reset-password-content_en.html")
            }
            (Self::ResetPasswordConfirm, Language::Zh) => {
                include_str!("../../resources/mail/content/reset-password-confirm-content_zh.html")
            }
            (Self::ResetPasswordConfirm, Language::En) => {
                include_str!("../../resources/mail/content/reset-password-confirm-content_en.html")
            }
            (Self::Login, Language::Zh) => {
                include_str!("../../resources/mail/content/login-content_zh.html")
            }
            (Self::Login, Language::En) => {
                include_str!("../../resources/mail/content/login-content_en.html")
            }
            (Self::Mfa, Language::Zh) => {
                include_str!("../../resources/mail/content/mfa-content_zh.html")
            }
            (Self::Mfa, Language::En) => {
                include_str!("../../resources/mail/content/mfa-content_en.html")
            }
            (Self::PasswordSoonExpiredRemind, Language::Zh) => {
                include_str!("../../resources/mail/content/password-soon-expired-content_zh.html")
            }
            (Self::PasswordSoonExpiredRemind, Language::En) => {
                include_str!("../../resources/mail/content/password-soon-expired-content_en.html")
            }
            (Self::WelcomeMail, Language::Zh) => {
                include_str!("../../resources/mail/content/welcome-mail-content_zh.html")
            }
            (Self::WelcomeMail, Language::En) => {
                include_str!("../../resources/mail/content/welcome-mail-content_en.html")
            }
        }
    }
}

impl BaseEnum for MailType {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        Messages::get0(&format!("display.mail_type.{}.desc", self.code_str()))
    }
}

fn mail_template_property(language: Language, key: &str) -> Option<String> {
    let source = match language {
        Language::En => EN_MAIL_TEMPLATE,
        Language::Zh => ZH_MAIL_TEMPLATE,
    };
    source.lines().find_map(|line| {
        let (name, value) = line.split_once('=')?;
        (name.trim() == key).then(|| unescape_property(value.trim()))
    })
}

fn unescape_property(value: &str) -> String {
    let mut out = String::with_capacity(value.len());
    let mut chars = value.chars().peekable();
    while let Some(ch) = chars.next() {
        if ch != '\\' {
            out.push(ch);
            continue;
        }
        match chars.next() {
            Some('u') => {
                let digits: String = (0..4).filter_map(|_| chars.next()).collect();
                if let Ok(code) = u32::from_str_radix(&digits, 16)
                    && let Some(decoded) = char::from_u32(code)
                {
                    out.push(decoded);
                }
            }
            Some('n') => out.push('\n'),
            Some('r') => out.push('\r'),
            Some('t') => out.push('\t'),
            Some('f') => out.push('\u{c}'),
            Some(other) => out.push(other),
            None => out.push('\\'),
        }
    }
    out
}

enum_with_code! {
    pub enum MessageCategory {
        Code => "code",
        Notice => "notice",
    }
}

impl BaseEnum for MessageCategory {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        Messages::get0(&format!("display.message_category.{}", self.code_str()))
    }
}

enum_with_code! {
    pub enum MessageNoticeChannel {
        Mail => "mail",
        Sms => "sms",
    }
}

impl BaseEnum for MessageNoticeChannel {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        Messages::get0(&format!("display.message_channel.{}", self.code_str()))
    }
}

enum_with_code! {
    pub enum SmsType {
        BindPhone => "bind_phone",
        BindPhoneSuccess => "bind_phone_success",
        UpdatePhone => "update_phone",
        ForgetPassword => "forget_password",
        UpdatePassword => "update_password",
        ResetPassword => "reset_password",
        ResetPasswordSuccess => "reset_password_success",
        Login => "login",
        Mfa => "mfa",
        WelcomeSms => "welcome_sms",
        PasswordSoonExpiredRemind => "password_soon_expired_remind",
    }
}

impl SmsType {
    pub fn category(&self) -> MessageCategory {
        match self {
            Self::BindPhone
            | Self::BindPhoneSuccess
            | Self::UpdatePhone
            | Self::ForgetPassword
            | Self::UpdatePassword
            | Self::Login
            | Self::Mfa => MessageCategory::Code,
            Self::ResetPassword
            | Self::ResetPasswordSuccess
            | Self::WelcomeSms
            | Self::PasswordSoonExpiredRemind => MessageCategory::Notice,
        }
    }
}

impl BaseEnum for SmsType {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        Messages::get0(&format!("display.sms_type.{}", self.code_str()))
    }
}

enum_with_code! {
    pub enum SyncStatus {
        Success => "success",
        Fail => "fail",
        Skip => "skip",
        Pending => "pending",
    }
}

impl BaseEnum for SyncStatus {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        match self {
            Self::Success => "Success",
            Self::Fail => "Failed",
            Self::Skip => "Skipped",
            Self::Pending => "Syncing",
        }
        .to_string()
    }
}

enum_with_code! {
    pub enum TriggerType {
        Manual => "manual",
        Job => "job",
    }
}

impl BaseEnum for TriggerType {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        match self {
            Self::Manual => "Manual trigger",
            Self::Job => "Scheduled trigger",
        }
        .to_string()
    }
}

enum_with_code! {
    pub enum UserStatus {
        Enabled => "enabled",
        Disabled => "disabled",
        Locked => "locked",
        ExpiredLocked => "expired_locked",
        PasswordExpiredLocked => "password_expired_locked",
    }
}

impl BaseEnum for UserStatus {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        Messages::get0(&format!("display.user_status.{}", self.code_str()))
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum ViewContentType {
    Default,
    Jpg,
    Gif,
    Jfif,
    Png,
    Ico,
    Jpeg,
    Svg,
    Jpe,
}

impl ViewContentType {
    const VALUES: [Self; 9] = [
        Self::Default,
        Self::Jpg,
        Self::Gif,
        Self::Jfif,
        Self::Png,
        Self::Ico,
        Self::Jpeg,
        Self::Svg,
        Self::Jpe,
    ];

    pub const fn suffix(self) -> &'static str {
        match self {
            Self::Default => "default",
            Self::Jpg => "jpg",
            Self::Gif => "gif",
            Self::Jfif => "jfif",
            Self::Png => "png",
            Self::Ico => "ico",
            Self::Jpeg => "jpeg",
            Self::Svg => "svg",
            Self::Jpe => "jpe",
        }
    }

    pub const fn content_type(self) -> &'static str {
        match self {
            Self::Default => "application/octet-stream",
            Self::Jpg | Self::Jfif | Self::Jpeg | Self::Jpe => "image/jpeg",
            Self::Gif => "image/gif",
            Self::Png => "image/png",
            Self::Ico => "image/vnd.microsoft.icon",
            Self::Svg => "image/svg+xml",
        }
    }

    pub const fn code_str(self) -> &'static str {
        self.suffix()
    }

    pub fn from_code(code: &str) -> Option<Self> {
        Self::VALUES
            .into_iter()
            .find(|value| value.suffix().eq_ignore_ascii_case(code))
    }

    pub fn from_content_type(content_type: &str) -> Option<Self> {
        Self::VALUES
            .into_iter()
            .find(|value| value.content_type().eq_ignore_ascii_case(content_type))
    }

    pub fn content_type_for_file(file_name: &str) -> &'static str {
        if file_name.is_empty() {
            return Self::Default.content_type();
        }
        Self::from_code(file_extension(file_name))
            .unwrap_or(Self::Default)
            .content_type()
    }

    pub fn suffix_for_content_type(content_type: &str) -> &'static str {
        Self::from_content_type(content_type)
            .unwrap_or(Self::Default)
            .suffix()
    }
}

fn file_extension(file_name: &str) -> &str {
    let last_dot = file_name.rfind('.');
    let last_separator = file_name.rfind(['/', '\\']);
    match last_dot {
        Some(dot) if last_separator.is_none_or(|separator| separator < dot) => {
            &file_name[dot + 1..]
        }
        _ => "",
    }
}

impl fmt::Display for ViewContentType {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        formatter.write_str(self.suffix())
    }
}

impl std::str::FromStr for ViewContentType {
    type Err = EnumParseError;

    fn from_str(value: &str) -> Result<Self, Self::Err> {
        Self::from_code(value).ok_or_else(|| EnumParseError::new("ViewContentType", value))
    }
}

impl serde::Serialize for ViewContentType {
    fn serialize<S>(&self, serializer: S) -> Result<S::Ok, S::Error>
    where
        S: serde::Serializer,
    {
        serializer.serialize_str(self.suffix())
    }
}

impl<'de> serde::Deserialize<'de> for ViewContentType {
    fn deserialize<D>(deserializer: D) -> Result<Self, D::Error>
    where
        D: serde::Deserializer<'de>,
    {
        let code = <String as serde::Deserialize>::deserialize(deserializer)?;
        Self::from_code(&code).ok_or_else(|| {
            <D::Error as serde::de::Error>::custom(EnumParseError::new("ViewContentType", &code))
        })
    }
}

#[cfg(test)]
pub(crate) mod test_support {
    use std::fmt::{Debug, Display};
    use std::str::FromStr;

    use brainid_support::i18n::{Locale, Messages};
    use serde::Serialize;
    use serde::de::DeserializeOwned;

    pub(crate) fn assert_code_round_trip<T>(
        values: &[T],
        code: impl Fn(&T) -> &'static str,
        from_code: impl Fn(&str) -> Option<T>,
    ) where
        T: Copy + Debug + PartialEq + Serialize + DeserializeOwned + FromStr + Display,
    {
        for value in values {
            let expected = code(value);
            assert_eq!(value.to_string(), expected);
            let parsed: T = expected.parse().ok().expect("registered code parses");
            assert_eq!(parsed, *value);
            assert_eq!(from_code(expected), Some(*value));
            let json = serde_json::to_string(value).expect("enum serializes");
            assert_eq!(
                json,
                serde_json::to_string(expected).expect("code serializes")
            );
            let decoded: T = serde_json::from_str(&json).expect("enum deserializes");
            assert_eq!(decoded, *value);
        }
        assert!(from_code("__unknown__").is_none());
        assert!("__unknown__".parse::<T>().is_err());
        assert!(serde_json::from_str::<T>("\"__unknown__\"").is_err());
    }

    pub(crate) fn assert_message_key(key: &str) {
        for locale in [Locale::ZhCn, Locale::EnUs] {
            assert!(
                Messages::find(locale, key).is_some(),
                "missing message key {key} for {locale:?}"
            );
        }
    }
}

#[cfg(test)]
mod tests {
    use brainid_support::enums::BaseEnum;
    use brainid_support::i18n::{Locale, Messages};

    use super::test_support::{assert_code_round_trip, assert_message_key};
    use super::*;

    const MAIL_TYPES: &[MailType] = &[
        MailType::BindEmail,
        MailType::UpdateBindMail,
        MailType::ForgetPassword,
        MailType::UpdatePassword,
        MailType::ResetPassword,
        MailType::ResetPasswordConfirm,
        MailType::Login,
        MailType::Mfa,
        MailType::PasswordSoonExpiredRemind,
        MailType::WelcomeMail,
    ];

    #[test]
    fn check_validity_type_round_trips_through_its_name() {
        assert_code_round_trip(
            &[
                CheckValidityType::Email,
                CheckValidityType::Phone,
                CheckValidityType::Name,
                CheckValidityType::Code,
                CheckValidityType::Username,
            ],
            |value| value.code_str(),
            CheckValidityType::from_code,
        );
    }

    #[test]
    fn language_round_trips_through_its_locale() {
        assert_eq!(Language::En.locale(), "en");
        assert_eq!(Language::Zh.locale(), "zh");
        assert_eq!(Language::En.desc(), "English");
        assert_eq!(Language::Zh.desc(), "Chinese");
        assert_code_round_trip(
            &[Language::En, Language::Zh],
            |value| value.code_str(),
            Language::from_code,
        );
    }

    #[test]
    fn mail_type_round_trips_through_its_code() {
        assert_code_round_trip(MAIL_TYPES, |value| value.code_str(), MailType::from_code);
    }

    #[test]
    fn mail_type_exposes_localized_names_descriptions_and_content_paths() {
        assert_eq!(MailType::BindEmail.name(), "绑定邮箱");
        assert_eq!(MailType::BindEmail.desc(), "用户绑定邮箱时发送。");
        assert_eq!(
            MailType::BindEmail.content(Some(Language::Zh)),
            "mail/content/bind-mail-content_zh.html"
        );
        assert_eq!(
            MailType::BindEmail.content(Some(Language::En)),
            "mail/content/bind-mail-content_en.html"
        );
        assert_eq!(
            MailType::BindEmail.content(None),
            "mail/content/bind-mail-content_en.html"
        );
        assert_eq!(
            MailType::ForgetPassword.content(Some(Language::Zh)),
            "mail/content/update-password-content_zh.html"
        );
        assert_eq!(
            MailType::ResetPasswordConfirm.content(Some(Language::En)),
            "mail/content/reset-password-confirm-content_en.html"
        );
    }

    #[test]
    fn mail_type_templates_exist_for_both_languages() {
        let resources = std::path::Path::new(env!("CARGO_MANIFEST_DIR")).join("resources");
        for value in MAIL_TYPES {
            for language in [Language::Zh, Language::En] {
                assert!(resources.join(value.content(Some(language))).is_file());
                assert!(!value.subject(Some(language)).trim().is_empty());
                assert!(!value.sender(Some(language)).trim().is_empty());
            }
        }
        assert!(
            MailType::BindEmail
                .subject(Some(Language::En))
                .contains("${verify_code}")
        );
        assert_eq!(
            MailType::BindEmail.sender(Some(Language::En)),
            "System account"
        );
        assert_eq!(MailType::BindEmail.sender(None), "System account");
    }

    #[test]
    fn message_category_round_trips_through_its_code() {
        assert_code_round_trip(
            &[MessageCategory::Code, MessageCategory::Notice],
            |value| value.code_str(),
            MessageCategory::from_code,
        );
    }

    #[test]
    fn message_notice_channel_round_trips_through_its_code() {
        assert_code_round_trip(
            &[MessageNoticeChannel::Mail, MessageNoticeChannel::Sms],
            |value| value.code_str(),
            MessageNoticeChannel::from_code,
        );
    }

    #[test]
    fn sms_type_round_trips_and_exposes_categories() {
        let values = [
            SmsType::BindPhone,
            SmsType::BindPhoneSuccess,
            SmsType::UpdatePhone,
            SmsType::ForgetPassword,
            SmsType::UpdatePassword,
            SmsType::ResetPassword,
            SmsType::ResetPasswordSuccess,
            SmsType::Login,
            SmsType::Mfa,
            SmsType::WelcomeSms,
            SmsType::PasswordSoonExpiredRemind,
        ];
        assert_code_round_trip(&values, |value| value.code_str(), SmsType::from_code);
        assert_eq!(SmsType::BindPhone.category(), MessageCategory::Code);
        assert_eq!(SmsType::ResetPassword.category(), MessageCategory::Notice);
        assert_eq!(SmsType::Login.category(), MessageCategory::Code);
        assert_eq!(
            SmsType::PasswordSoonExpiredRemind.category(),
            MessageCategory::Notice
        );
    }

    #[test]
    fn sync_status_round_trips_through_its_code() {
        let values = [
            SyncStatus::Success,
            SyncStatus::Fail,
            SyncStatus::Skip,
            SyncStatus::Pending,
        ];
        assert_code_round_trip(&values, |value| value.code_str(), SyncStatus::from_code);
        assert_eq!(SyncStatus::Success.desc(), "Success");
        assert_eq!(SyncStatus::Pending.desc(), "Syncing");
    }

    #[test]
    fn trigger_type_round_trips_through_its_code() {
        assert_code_round_trip(
            &[TriggerType::Manual, TriggerType::Job],
            |value| value.code_str(),
            TriggerType::from_code,
        );
        assert_eq!(TriggerType::Manual.desc(), "Manual trigger");
        assert_eq!(TriggerType::Job.desc(), "Scheduled trigger");
    }

    #[test]
    fn user_status_round_trips_through_its_code() {
        let values = [
            UserStatus::Enabled,
            UserStatus::Disabled,
            UserStatus::Locked,
            UserStatus::ExpiredLocked,
            UserStatus::PasswordExpiredLocked,
        ];
        assert_code_round_trip(&values, |value| value.code_str(), UserStatus::from_code);
        assert_eq!(UserStatus::Enabled.desc(), "启用");
        assert_eq!(UserStatus::PasswordExpiredLocked.desc(), "密码过期锁定");
    }

    #[test]
    fn view_content_type_round_trips_through_its_suffix() {
        let values = [
            ViewContentType::Default,
            ViewContentType::Jpg,
            ViewContentType::Gif,
            ViewContentType::Jfif,
            ViewContentType::Png,
            ViewContentType::Ico,
            ViewContentType::Jpeg,
            ViewContentType::Svg,
            ViewContentType::Jpe,
        ];
        assert_code_round_trip(&values, |value| value.suffix(), ViewContentType::from_code);
    }

    #[test]
    fn view_content_type_maps_file_names_and_media_types() {
        assert_eq!(
            ViewContentType::content_type_for_file("photo.jpg"),
            "image/jpeg"
        );
        assert_eq!(
            ViewContentType::content_type_for_file("photo.JFIF"),
            "image/jpeg"
        );
        assert_eq!(
            ViewContentType::content_type_for_file("archive.tar.PNG"),
            "image/png"
        );
        assert_eq!(
            ViewContentType::content_type_for_file(""),
            "application/octet-stream"
        );
        assert_eq!(
            ViewContentType::content_type_for_file("dir.with.dot/noext"),
            "application/octet-stream"
        );
        assert_eq!(
            ViewContentType::content_type_for_file("icon.ico"),
            "image/vnd.microsoft.icon"
        );
        assert_eq!(
            ViewContentType::content_type_for_file("vector.svg"),
            "image/svg+xml"
        );
        assert_eq!(
            ViewContentType::content_type_for_file("file.unknown"),
            "application/octet-stream"
        );
        assert_eq!(
            ViewContentType::suffix_for_content_type("image/jpeg"),
            "jpg"
        );
        assert_eq!(
            ViewContentType::suffix_for_content_type("IMAGE/JPEG"),
            "jpg"
        );
        assert_eq!(
            ViewContentType::suffix_for_content_type("image/svg+xml"),
            "svg"
        );
        assert_eq!(
            ViewContentType::suffix_for_content_type("application/octet-stream"),
            "default"
        );
        assert_eq!(
            ViewContentType::suffix_for_content_type("text/plain"),
            "default"
        );
        assert_eq!(ViewContentType::Jpe.suffix(), "jpe");
        assert_eq!(ViewContentType::Jpe.content_type(), "image/jpeg");
    }

    #[test]
    fn localized_descriptions_exist_in_both_bundles() {
        for value in MAIL_TYPES {
            assert_message_key(&format!("display.mail_type.{}.name", value.code_str()));
            assert_message_key(&format!("display.mail_type.{}.desc", value.code_str()));
        }
        for value in [MessageCategory::Code, MessageCategory::Notice] {
            assert_message_key(&format!("display.message_category.{}", value.code_str()));
        }
        for value in [MessageNoticeChannel::Mail, MessageNoticeChannel::Sms] {
            assert_message_key(&format!("display.message_channel.{}", value.code_str()));
        }
        for value in [
            SmsType::BindPhone,
            SmsType::BindPhoneSuccess,
            SmsType::UpdatePhone,
            SmsType::ForgetPassword,
            SmsType::UpdatePassword,
            SmsType::ResetPassword,
            SmsType::ResetPasswordSuccess,
            SmsType::Login,
            SmsType::Mfa,
            SmsType::WelcomeSms,
            SmsType::PasswordSoonExpiredRemind,
        ] {
            assert_message_key(&format!("display.sms_type.{}", value.code_str()));
        }
        for value in [
            UserStatus::Enabled,
            UserStatus::Disabled,
            UserStatus::Locked,
            UserStatus::ExpiredLocked,
            UserStatus::PasswordExpiredLocked,
        ] {
            assert_message_key(&format!("display.user_status.{}", value.code_str()));
        }
    }

    #[test]
    fn localized_descriptions_use_the_chinese_bundle_by_default() {
        assert_eq!(MailType::BindEmail.name(), "绑定邮箱");
        assert_eq!(MailType::BindEmail.desc(), "用户绑定邮箱时发送。");
        assert_eq!(SmsType::Login.desc(), "登录验证");
        assert_eq!(MessageCategory::Code.desc(), "验证码");
        assert_eq!(MessageNoticeChannel::Mail.desc(), "邮件");
        assert_eq!(UserStatus::Enabled.desc(), "启用");
    }

    #[tokio::test]
    async fn localized_descriptions_use_the_english_bundle_under_an_english_locale() {
        brainid_support::i18n::with_locale(Locale::EnUs, async {
            assert_eq!(MailType::BindEmail.name(), "Bind email");
            assert_eq!(
                MailType::BindEmail.desc(),
                "Sent when a user binds an email address."
            );
            assert_eq!(SmsType::Login.desc(), "Login verification");
            assert_eq!(MessageCategory::Code.desc(), "Verification code");
            assert_eq!(MessageNoticeChannel::Mail.desc(), "Email");
            assert_eq!(UserStatus::Enabled.desc(), "Enabled");
        })
        .await;
    }

    #[test]
    fn parse_error_reports_the_localized_type_not_found_message() {
        let error = "bogus".parse::<UserStatus>().unwrap_err();
        assert_eq!(error.enum_name(), "UserStatus");
        assert_eq!(error.value(), "bogus");
        assert!(error.to_string().starts_with(&Messages::get_locale(
            Locale::ZhCn,
            "error.communal.enum.type_not_found",
            &[]
        )));
    }
}
