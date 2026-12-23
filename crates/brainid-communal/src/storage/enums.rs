use std::fmt;
use std::str::FromStr;

use brainid_support::i18n::Messages;
use serde::{Deserialize, Deserializer, Serialize, Serializer};

use crate::enums::EnumParseError;
use crate::storage::exception::StorageProviderException;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum StorageProvider {
    AliyunOss,
    TencentCos,
    QiniuKodo,
    Minio,
    S3,
}

impl StorageProvider {
    pub const VALUES: [Self; 5] = [
        Self::AliyunOss,
        Self::TencentCos,
        Self::QiniuKodo,
        Self::Minio,
        Self::S3,
    ];

    pub const fn code(self) -> &'static str {
        match self {
            Self::AliyunOss => "aliyun_oss",
            Self::TencentCos => "tencent_cos",
            Self::QiniuKodo => "qiniu_kodo",
            Self::Minio => "minio",
            Self::S3 => "s3",
        }
    }

    pub fn from_code(code: &str) -> Option<Self> {
        Self::VALUES.into_iter().find(|value| value.code() == code)
    }

    pub fn desc(self) -> String {
        Messages::get0(&format!("display.storage_provider.{}", self.code()))
    }

    pub fn get_type(code: &str) -> Result<Self, StorageProviderException> {
        Self::from_code(code).ok_or_else(|| {
            StorageProviderException::new(Messages::get0("error.communal.enum.provider_not_found"))
        })
    }
}

impl fmt::Display for StorageProvider {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        formatter.write_str(self.code())
    }
}

impl FromStr for StorageProvider {
    type Err = EnumParseError;

    fn from_str(value: &str) -> Result<Self, Self::Err> {
        Self::from_code(value).ok_or_else(|| EnumParseError::new("StorageProvider", value))
    }
}

impl Serialize for StorageProvider {
    fn serialize<S>(&self, serializer: S) -> Result<S::Ok, S::Error>
    where
        S: Serializer,
    {
        serializer.serialize_str(self.code())
    }
}

impl<'de> Deserialize<'de> for StorageProvider {
    fn deserialize<D>(deserializer: D) -> Result<Self, D::Error>
    where
        D: Deserializer<'de>,
    {
        let code = String::deserialize(deserializer)?;
        Self::from_code(&code)
            .ok_or_else(|| serde::de::Error::custom(EnumParseError::new("StorageProvider", &code)))
    }
}

pub struct StorageProviderConverter;

impl StorageProviderConverter {
    pub fn convert_to_database_column(attribute: Option<StorageProvider>) -> Option<&'static str> {
        attribute.map(StorageProvider::code)
    }

    pub fn convert_to_entity_attribute(
        db_data: &str,
    ) -> Result<StorageProvider, StorageProviderException> {
        StorageProvider::get_type(db_data)
    }
}

#[cfg(test)]
mod tests {
    use brainid_support::i18n::{Locale, Messages};

    use super::*;

    #[test]
    fn provider_codes_round_trip_and_have_descriptions() {
        for provider in StorageProvider::VALUES {
            assert_eq!(StorageProvider::from_code(provider.code()), Some(provider));
            assert_eq!(provider.to_string(), provider.code());
            assert_eq!(
                provider.code().parse::<StorageProvider>().expect("parses"),
                provider
            );
            assert_eq!(
                serde_json::to_string(&provider).unwrap(),
                format!("\"{}\"", provider.code())
            );
            let decoded: StorageProvider =
                serde_json::from_str(&format!("\"{}\"", provider.code())).unwrap();
            assert_eq!(decoded, provider);
            assert_eq!(
                provider.desc(),
                Messages::get_locale(
                    Locale::ZhCn,
                    &format!("display.storage_provider.{}", provider.code()),
                    &[]
                )
            );
        }
    }

    #[test]
    fn unknown_provider_codes_are_rejected() {
        assert_eq!(StorageProvider::from_code("ftp"), None);
        assert!("ftp".parse::<StorageProvider>().is_err());
        assert!(serde_json::from_str::<StorageProvider>("\"ftp\"").is_err());
        let error = StorageProvider::get_type("ftp").unwrap_err();
        assert_eq!(error.http_status(), 500);
        assert_eq!(
            error.description(),
            Messages::get0("error.communal.enum.provider_not_found")
        );
    }

    #[test]
    fn converter_uses_the_provider_code() {
        assert_eq!(
            StorageProviderConverter::convert_to_database_column(Some(StorageProvider::Minio)),
            Some("minio")
        );
        assert_eq!(
            StorageProviderConverter::convert_to_database_column(None),
            None
        );
        assert_eq!(
            StorageProviderConverter::convert_to_entity_attribute("s3").unwrap(),
            StorageProvider::S3
        );
    }

    #[tokio::test]
    async fn descriptions_follow_the_current_locale() {
        let english = brainid_support::i18n::with_locale(Locale::EnUs, async {
            StorageProvider::AliyunOss.desc()
        })
        .await;
        assert_eq!(english, "Alibaba Cloud OSS");
        let chinese = brainid_support::i18n::with_locale(Locale::ZhCn, async {
            StorageProvider::AliyunOss.desc()
        })
        .await;
        assert_eq!(
            chinese,
            Messages::get_locale(Locale::ZhCn, "display.storage_provider.aliyun_oss", &[])
        );
    }
}
