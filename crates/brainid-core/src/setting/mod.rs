pub mod geo_ip_provider_constants;
pub mod message_setting_constants;
pub mod password_policy_setting_constants;
pub mod security_setting_constants;
pub mod storage_provider_setting_constants;

use crate::error::CoreError;

pub trait SettingRepository: Send + Sync {
    fn find_by_name(&self, name: &str) -> Result<Option<String>, CoreError>;
    fn find_by_name_in(&self, names: &[&str]) -> Result<Vec<(String, String)>, CoreError> {
        let mut entries = Vec::new();
        for name in names {
            if let Some(value) = self.find_by_name(name)? {
                entries.push(((*name).to_string(), value));
            }
        }
        Ok(entries)
    }
    fn save(&self, name: &str, value: &str) -> Result<(), CoreError>;
}

pub fn value_or_default(
    repository: &dyn SettingRepository,
    name: &str,
    defaults: &[(&str, &str)],
) -> Result<String, CoreError> {
    if let Some(value) = repository.find_by_name(name)? {
        return Ok(value);
    }
    defaults
        .iter()
        .find(|(key, _)| *key == name)
        .map(|(_, value)| (*value).to_string())
        .ok_or_else(|| CoreError::MissingDefault {
            name: name.to_string(),
        })
}

pub fn parse_bool(value: &str) -> bool {
    value.eq_ignore_ascii_case("true")
}

pub fn parse_i64_setting(name: &str, value: &str) -> Result<i64, CoreError> {
    value.parse::<i64>().map_err(|_| CoreError::InvalidSetting {
        name: name.to_string(),
        value: value.to_string(),
    })
}

pub fn parse_usize_setting(name: &str, value: &str) -> Result<usize, CoreError> {
    let parsed = parse_i64_setting(name, value)?;
    usize::try_from(parsed).map_err(|_| CoreError::InvalidSetting {
        name: name.to_string(),
        value: value.to_string(),
    })
}

pub fn has_text(value: &str) -> bool {
    value.chars().any(|character| !character.is_whitespace())
}
