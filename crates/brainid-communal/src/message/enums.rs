use brainid_support::enums::BaseEnum;
use brainid_support::i18n::Messages;

enum_with_code! {
    pub enum MailProvider {
        Customize => "customize",
        Tencent => "tencent",
        Aliyun => "aliyun",
        Netease => "netease",
    }
}

impl MailProvider {
    pub fn name(&self) -> String {
        Messages::get0(&format!("display.mail_provider.{}", self.code_str()))
    }

    pub const fn smtp_url(self) -> Option<&'static str> {
        match self {
            Self::Customize => None,
            Self::Tencent => Some("smtp.exmail.qq.com"),
            Self::Aliyun => Some("smtp.mxhichina.com"),
            Self::Netease => Some("smtp.163.com"),
        }
    }

    pub const fn port(self) -> Option<u16> {
        match self {
            Self::Customize => None,
            Self::Tencent | Self::Aliyun | Self::Netease => Some(25),
        }
    }

    pub const fn ssl_port(self) -> Option<u16> {
        match self {
            Self::Customize => None,
            Self::Tencent | Self::Aliyun | Self::Netease => Some(465),
        }
    }
}

impl BaseEnum for MailProvider {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        String::new()
    }
}

enum_with_code! {
    pub enum MailSafetyType {
        None => "none",
        Ssl => "ssl",
    }
}

impl BaseEnum for MailSafetyType {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        Messages::get0(&format!("display.mail_safety_type.{}", self.code_str()))
    }
}

enum_with_code! {
    pub enum MessageType {
        Mail => "mail",
        Sms => "sms",
    }
}

impl BaseEnum for MessageType {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        match self {
            Self::Mail => "Email",
            Self::Sms => "SMS",
        }
        .to_string()
    }
}

enum_with_code! {
    pub enum SmsProvider {
        Aliyun => "aliyun",
        Tencent => "tencent",
        Qiniu => "qiniu",
    }
}

impl BaseEnum for SmsProvider {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        Messages::get0(&format!("display.sms_provider.{}", self.code_str()))
    }
}

#[cfg(test)]
mod tests {
    use brainid_support::enums::BaseEnum;
    use brainid_support::i18n::{Locale, Messages};

    use crate::enums::test_support::{assert_code_round_trip, assert_message_key};

    use super::*;

    #[test]
    fn mail_provider_round_trips_through_its_code() {
        let values = [
            MailProvider::Customize,
            MailProvider::Tencent,
            MailProvider::Aliyun,
            MailProvider::Netease,
        ];
        assert_code_round_trip(&values, |value| value.code_str(), MailProvider::from_code);
        assert_eq!(MailProvider::Customize.desc(), "");
    }

    #[test]
    fn mail_provider_exposes_default_smtp_settings() {
        assert_eq!(MailProvider::Customize.smtp_url(), None);
        assert_eq!(MailProvider::Customize.port(), None);
        assert_eq!(MailProvider::Customize.ssl_port(), None);
        assert_eq!(MailProvider::Tencent.smtp_url(), Some("smtp.exmail.qq.com"));
        assert_eq!(MailProvider::Tencent.port(), Some(25));
        assert_eq!(MailProvider::Tencent.ssl_port(), Some(465));
        assert_eq!(MailProvider::Aliyun.smtp_url(), Some("smtp.mxhichina.com"));
        assert_eq!(MailProvider::Aliyun.port(), Some(25));
        assert_eq!(MailProvider::Aliyun.ssl_port(), Some(465));
        assert_eq!(MailProvider::Netease.smtp_url(), Some("smtp.163.com"));
        assert_eq!(MailProvider::Netease.port(), Some(25));
        assert_eq!(MailProvider::Netease.ssl_port(), Some(465));
        assert_eq!(MailProvider::Aliyun.name(), "阿里邮箱");
    }

    #[test]
    fn mail_safety_type_round_trips_through_its_code() {
        assert_code_round_trip(
            &[MailSafetyType::None, MailSafetyType::Ssl],
            |value| value.code_str(),
            MailSafetyType::from_code,
        );
        assert_eq!(MailSafetyType::None.desc(), "无");
        assert_eq!(MailSafetyType::Ssl.desc(), "SSL");
    }

    #[test]
    fn message_type_round_trips_through_its_code() {
        assert_code_round_trip(
            &[MessageType::Mail, MessageType::Sms],
            |value| value.code_str(),
            MessageType::from_code,
        );
        assert_eq!(MessageType::Mail.desc(), "Email");
        assert_eq!(MessageType::Sms.desc(), "SMS");
    }

    #[test]
    fn sms_provider_round_trips_through_its_code() {
        let values = [
            SmsProvider::Aliyun,
            SmsProvider::Tencent,
            SmsProvider::Qiniu,
        ];
        assert_code_round_trip(&values, |value| value.code_str(), SmsProvider::from_code);
        assert_eq!(SmsProvider::Aliyun.desc(), "阿里云");
    }

    #[test]
    fn message_enum_description_keys_exist_in_both_bundles() {
        for value in [
            MailProvider::Customize,
            MailProvider::Tencent,
            MailProvider::Aliyun,
            MailProvider::Netease,
        ] {
            assert_message_key(&format!("display.mail_provider.{}", value.code_str()));
        }
        for value in [MailSafetyType::None, MailSafetyType::Ssl] {
            assert_message_key(&format!("display.mail_safety_type.{}", value.code_str()));
        }
        for value in [
            SmsProvider::Aliyun,
            SmsProvider::Tencent,
            SmsProvider::Qiniu,
        ] {
            assert_message_key(&format!("display.sms_provider.{}", value.code_str()));
        }
    }

    #[test]
    fn message_enum_descriptions_use_the_english_bundle_when_requested() {
        assert_eq!(
            Messages::get_locale(Locale::EnUs, "display.mail_provider.aliyun", &[]),
            "Alibaba Mail"
        );
        assert_eq!(
            Messages::get_locale(Locale::EnUs, "display.sms_provider.aliyun", &[]),
            "Alibaba Cloud"
        );
        assert_eq!(
            Messages::get_locale(Locale::EnUs, "display.mail_safety_type.none", &[]),
            "None"
        );
    }
}
