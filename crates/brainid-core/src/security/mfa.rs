use std::sync::Arc;

use brainid_communal::enums::authn::MfaMethod;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;

use crate::error::CoreError;
use crate::setting::SettingRepository;
use crate::setting::has_text;
use crate::setting::security_setting_constants::SECURITY_MFA_CONFIG;

pub const SUPPORTED_METHODS: [MfaMethod; 3] = [MfaMethod::Sms, MfaMethod::Email, MfaMethod::Otp];

#[derive(Clone)]
pub struct MfaConfigurationService {
    setting_repository: Arc<dyn SettingRepository>,
}

impl MfaConfigurationService {
    pub fn new(setting_repository: Arc<dyn SettingRepository>) -> Self {
        Self { setting_repository }
    }

    pub fn get_enabled_methods(&self) -> Result<Vec<MfaMethod>, CoreError> {
        let Some(value) = self.setting_repository.find_by_name(SECURITY_MFA_CONFIG)? else {
            return Ok(SUPPORTED_METHODS.to_vec());
        };
        if !has_text(&value) {
            return Ok(Vec::new());
        }
        let mut selected = Vec::new();
        for token in value.split(',') {
            let token = token.trim();
            if token.is_empty() {
                continue;
            }
            let method = MfaMethod::from_code(token).ok_or_else(|| CoreError::InvalidEnum {
                enum_name: "MfaMethod",
                value: token.to_string(),
            })?;
            if self.is_supported(method) && !selected.contains(&method) {
                selected.push(method);
            }
        }
        Ok(SUPPORTED_METHODS
            .iter()
            .copied()
            .filter(|method| selected.contains(method))
            .collect())
    }

    pub fn is_supported(&self, method: MfaMethod) -> bool {
        SUPPORTED_METHODS.contains(&method)
    }

    pub fn save_enabled_methods(&self, methods: &[MfaMethod]) -> Result<(), CoreError> {
        for method in methods {
            if !self.is_supported(*method) {
                return Err(CoreError::BrainId(BrainIdException::with_status(
                    Messages::get(
                        "error.core.mfa.method_not_supported",
                        &[method.code_str().to_string()],
                    ),
                    400,
                )));
            }
        }
        let normalized: Vec<MfaMethod> = SUPPORTED_METHODS
            .iter()
            .copied()
            .filter(|method| methods.contains(method))
            .collect();
        let value = normalized
            .iter()
            .map(|method| method.code_str())
            .collect::<Vec<_>>()
            .join(",");
        self.setting_repository.save(SECURITY_MFA_CONFIG, &value)
    }
}

#[cfg(test)]
mod tests {
    use std::collections::HashMap;
    use std::sync::Mutex;

    use super::*;

    #[derive(Default)]
    struct MemorySettings {
        values: Mutex<HashMap<String, String>>,
        saved: Mutex<Vec<(String, String)>>,
    }

    impl MemorySettings {
        fn set(&self, name: &str, value: &str) {
            self.values
                .lock()
                .unwrap()
                .insert(name.to_string(), value.to_string());
        }

        fn saved(&self) -> Vec<(String, String)> {
            self.saved.lock().unwrap().clone()
        }
    }

    impl SettingRepository for MemorySettings {
        fn find_by_name(&self, name: &str) -> Result<Option<String>, CoreError> {
            Ok(self.values.lock().unwrap().get(name).cloned())
        }

        fn save(&self, name: &str, value: &str) -> Result<(), CoreError> {
            self.saved
                .lock()
                .unwrap()
                .push((name.to_string(), value.to_string()));
            self.values
                .lock()
                .unwrap()
                .insert(name.to_string(), value.to_string());
            Ok(())
        }
    }

    fn service(settings: Arc<MemorySettings>) -> MfaConfigurationService {
        MfaConfigurationService::new(settings)
    }

    #[test]
    fn enables_all_supported_methods_by_default_when_no_setting_exists() {
        let settings = Arc::new(MemorySettings::default());
        let methods = service(settings).get_enabled_methods().unwrap();
        assert_eq!(
            methods,
            vec![MfaMethod::Sms, MfaMethod::Email, MfaMethod::Otp]
        );
    }

    #[test]
    fn reads_stored_enabled_methods_and_treats_empty_setting_as_all_disabled() {
        let settings = Arc::new(MemorySettings::default());
        settings.set(SECURITY_MFA_CONFIG, "SMS,OTP");
        let service = service(settings.clone());
        assert_eq!(
            service.get_enabled_methods().unwrap(),
            vec![MfaMethod::Sms, MfaMethod::Otp]
        );
        settings.set(SECURITY_MFA_CONFIG, "");
        assert!(service.get_enabled_methods().unwrap().is_empty());
        settings.set(SECURITY_MFA_CONFIG, "   ");
        assert!(service.get_enabled_methods().unwrap().is_empty());
    }

    #[test]
    fn filters_unsupported_methods_from_stored_settings() {
        let settings = Arc::new(MemorySettings::default());
        settings.set(SECURITY_MFA_CONFIG, " SMS, FACE, , OTP ");
        let methods = service(settings).get_enabled_methods().unwrap();
        assert_eq!(methods, vec![MfaMethod::Sms, MfaMethod::Otp]);
    }

    #[test]
    fn rejects_unknown_method_tokens_in_stored_settings() {
        let settings = Arc::new(MemorySettings::default());
        settings.set(SECURITY_MFA_CONFIG, "SMS,BOGUS");
        assert!(matches!(
            service(settings).get_enabled_methods().unwrap_err(),
            CoreError::InvalidEnum { .. }
        ));
    }

    #[test]
    fn rejects_unsupported_biometric_methods_without_saving() {
        let settings = Arc::new(MemorySettings::default());
        let service = service(settings.clone());
        let error = service
            .save_enabled_methods(&[MfaMethod::Face])
            .unwrap_err();
        let exception = error.as_brain_id().unwrap();
        assert_eq!(exception.http_status(), 400);
        assert!(exception.description().contains("FACE"));
        assert!(settings.saved().is_empty());
        assert!(!service.is_supported(MfaMethod::Fingerprint));
        assert!(service.is_supported(MfaMethod::Otp));
    }

    #[test]
    fn normalizes_and_persists_supported_methods() {
        let settings = Arc::new(MemorySettings::default());
        let service = service(settings.clone());
        service
            .save_enabled_methods(&[MfaMethod::Email, MfaMethod::Sms, MfaMethod::Email])
            .unwrap();
        assert_eq!(
            settings.saved(),
            vec![(SECURITY_MFA_CONFIG.to_string(), "SMS,EMAIL".to_string())]
        );
        assert_eq!(
            service.get_enabled_methods().unwrap(),
            vec![MfaMethod::Sms, MfaMethod::Email]
        );
    }
}
