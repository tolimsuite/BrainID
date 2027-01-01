use std::sync::Arc;

use brainid_application_form::FormProtocolConfig;
use brainid_communal::enums::app::FormEncryptType;
use brainid_protocol_core::ProtocolPrincipal;
use brainid_support::crypto;
use brainid_support::i18n::Messages;

use crate::authorization::FormAuthorizationService;
use crate::client::FormRegisteredClient;
use crate::constant::FORM_ERROR_URI;
use crate::error::{FormAuthenticationException, FormError, FormErrorCodes};

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct FormRequestAuthenticationToken {
    pub principal: Option<ProtocolPrincipal>,
    pub config: FormProtocolConfig,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct FormAuthenticationToken {
    pub principal: ProtocolPrincipal,
    pub account_username: String,
    pub account_credential: String,
    pub config: FormProtocolConfig,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum FormAuthenticationOutcome {
    Skipped(FormRequestAuthenticationToken),
    Authenticated(FormAuthenticationToken),
}

pub trait FormCredentialDecoder: Send + Sync {
    fn decrypt(&self, content: Option<&str>) -> Result<Option<String>, String>;
}

#[derive(Debug, Clone)]
pub struct AesSecretCredentialDecoder {
    secret: String,
}

impl AesSecretCredentialDecoder {
    pub fn new(secret: impl Into<String>) -> Self {
        Self {
            secret: secret.into(),
        }
    }
}

impl FormCredentialDecoder for AesSecretCredentialDecoder {
    fn decrypt(&self, content: Option<&str>) -> Result<Option<String>, String> {
        let Some(content) = content else {
            return Ok(None);
        };
        if content.trim().is_empty() {
            return Ok(None);
        }
        crypto::aes_gcm_decrypt(content, &self.secret)
            .map(Some)
            .map_err(|error| error.to_string())
    }
}

pub struct FormAuthenticationTokenProvider {
    authorization_service: Arc<dyn FormAuthorizationService>,
    credential_decoder: Arc<dyn FormCredentialDecoder>,
}

impl FormAuthenticationTokenProvider {
    pub fn new(
        authorization_service: Arc<dyn FormAuthorizationService>,
        credential_decoder: Arc<dyn FormCredentialDecoder>,
    ) -> Self {
        Self {
            authorization_service,
            credential_decoder,
        }
    }

    pub async fn authenticate(
        &self,
        request: FormRequestAuthenticationToken,
    ) -> Result<FormAuthenticationOutcome, FormAuthenticationException> {
        let Some(principal) = request.principal.as_ref() else {
            return Ok(FormAuthenticationOutcome::Skipped(request));
        };
        if !principal.authenticated {
            return Ok(FormAuthenticationOutcome::Skipped(request));
        }
        let Some(user) = principal.user.as_ref() else {
            return Err(server_error());
        };
        let config = &request.config;
        let client = FormRegisteredClient::new(
            config.app_id.clone(),
            config.app_code.clone(),
            config.client_id.clone(),
            config.app_name.clone(),
        );
        let account = match self
            .authorization_service
            .get_default_login_account(&client, user)
            .await
        {
            Ok(account) => account,
            Err(exception) if exception.error_code() == "app_account_not_exist" => {
                return Err(authentication_exception(
                    FormErrorCodes::APP_ACCOUNT_NOT_EXIST,
                    "error.protocol.app_account_not_exist",
                ));
            }
            Err(_) => return Err(server_error()),
        };
        let decrypted_password = self
            .credential_decoder
            .decrypt(account.password.as_deref())
            .map_err(|_| server_error())?;
        let credential = encrypt_field(
            decrypted_password.as_deref(),
            config.password_encrypt_type,
            config.password_encrypt_key.as_deref(),
        )
        .map_err(|_| server_error())?
        .ok_or_else(server_error)?;
        let username = encrypt_field(
            account.username.as_deref(),
            config.username_encrypt_type,
            config.username_encrypt_key.as_deref(),
        )
        .map_err(|_| server_error())?
        .ok_or_else(server_error)?;
        Ok(FormAuthenticationOutcome::Authenticated(
            FormAuthenticationToken {
                principal: principal.clone(),
                account_username: username,
                account_credential: credential,
                config: request.config.clone(),
            },
        ))
    }
}

fn encrypt_field(
    value: Option<&str>,
    encryption_type: Option<FormEncryptType>,
    encryption_key: Option<&str>,
) -> Result<Option<String>, String> {
    let Some(encryption_type) = encryption_type else {
        return Ok(value.map(str::to_string));
    };
    let Some(value) = value else {
        return Ok(None);
    };
    match encryption_type {
        FormEncryptType::Base64 => Ok(Some(crypto::base64(value.as_bytes()))),
        FormEncryptType::Md5 => {
            // Deprecated legacy mode: existing applications keep working, but configuration
            // validation rejects MD5 for new or updated applications.
            tracing::warn!("{}", Messages::get0("log.protocol.form.md5_deprecated"));
            Ok(Some(crypto::md5_hex(value.as_bytes())))
        }
        FormEncryptType::Aes => {
            if value.trim().is_empty() {
                return Ok(None);
            }
            let key = encryption_key.ok_or_else(|| "encryption key is missing".to_string())?;
            crypto::aes_gcm_encrypt(value, key)
                .map(Some)
                .map_err(|error| error.to_string())
        }
    }
}

fn authentication_exception(
    error_code: &str,
    description_key: &str,
) -> FormAuthenticationException {
    FormAuthenticationException::new(FormError::with_details(
        error_code,
        Some(Messages::get0(description_key)),
        Some(FORM_ERROR_URI.to_string()),
    ))
}

fn server_error() -> FormAuthenticationException {
    authentication_exception(
        FormErrorCodes::SERVER_ERROR,
        "error.protocol.form.authentication_failed",
    )
}

#[cfg(test)]
mod tests {
    use std::sync::Mutex;

    use async_trait::async_trait;
    use brainid_protocol_core::{LoginAccount, ProtocolUser};
    use brainid_support::exception::BrainIdException;

    use super::*;
    use brainid_protocol_core::registered_client::RegisteredClient;

    #[derive(Default)]
    struct StubAuthorizationService {
        calls: Mutex<Vec<(String, String, String, String)>>,
        result: Option<Result<LoginAccount, BrainIdException>>,
    }

    #[async_trait]
    impl FormAuthorizationService for StubAuthorizationService {
        async fn get_default_login_account(
            &self,
            client: &FormRegisteredClient,
            user: &ProtocolUser,
        ) -> Result<LoginAccount, BrainIdException> {
            self.calls.lock().unwrap().push((
                client.id().to_string(),
                client.code().to_string(),
                client.client_id().to_string(),
                user.id.clone(),
            ));
            self.result
                .clone()
                .unwrap_or_else(|| Ok(LoginAccount::default()))
        }
    }

    struct FixedDecoder {
        value: Option<String>,
    }

    impl FormCredentialDecoder for FixedDecoder {
        fn decrypt(&self, content: Option<&str>) -> Result<Option<String>, String> {
            if content.is_some() {
                Ok(self.value.clone())
            } else {
                Ok(None)
            }
        }
    }

    fn form_config() -> FormProtocolConfig {
        FormProtocolConfig {
            app_id: "app-id".to_string(),
            app_name: "App".to_string(),
            client_id: "client-id".to_string(),
            client_secret: "client-secret".to_string(),
            app_code: "app-code".to_string(),
            app_template: "form".to_string(),
            ..Default::default()
        }
    }

    fn user() -> ProtocolUser {
        ProtocolUser {
            id: "user-id".to_string(),
            username: "alice".to_string(),
            ..ProtocolUser::default()
        }
    }

    fn principal() -> ProtocolPrincipal {
        ProtocolPrincipal::authenticated(user())
    }

    fn account() -> LoginAccount {
        LoginAccount {
            username: Some("account".to_string()),
            password: Some("encrypted".to_string()),
            ..Default::default()
        }
    }

    fn new_provider(service: Arc<StubAuthorizationService>) -> FormAuthenticationTokenProvider {
        FormAuthenticationTokenProvider::new(
            service,
            Arc::new(FixedDecoder {
                value: Some("secret".to_string()),
            }),
        )
    }

    #[tokio::test]
    async fn authenticates_authenticated_principal_with_default_account() {
        let config = form_config();
        let authorization_service = Arc::new(StubAuthorizationService {
            calls: Mutex::new(Vec::new()),
            result: Some(Ok(account())),
        });
        let provider = new_provider(authorization_service.clone());
        let request = FormRequestAuthenticationToken {
            principal: Some(principal()),
            config: config.clone(),
        };
        let outcome = provider.authenticate(request).await.unwrap();
        let FormAuthenticationOutcome::Authenticated(token) = outcome else {
            panic!("expected authenticated outcome");
        };
        assert_eq!(token.config, config);
        assert_eq!(token.account_username, "account");
        assert_eq!(token.account_credential, "secret");
        assert_eq!(token.principal, principal());
        assert_eq!(
            authorization_service.calls.lock().unwrap().as_slice(),
            &[(
                "app-id".to_string(),
                "app-code".to_string(),
                "client-id".to_string(),
                "user-id".to_string(),
            )]
        );
    }

    #[tokio::test]
    async fn leaves_unauthenticated_principal_for_next_provider() {
        let request = FormRequestAuthenticationToken {
            principal: Some(ProtocolPrincipal::anonymous()),
            config: form_config(),
        };
        let authorization_service = Arc::new(StubAuthorizationService::default());
        let provider = new_provider(authorization_service.clone());
        let outcome = provider.authenticate(request.clone()).await.unwrap();
        assert_eq!(outcome, FormAuthenticationOutcome::Skipped(request));
        assert!(authorization_service.calls.lock().unwrap().is_empty());

        let request = FormRequestAuthenticationToken {
            principal: None,
            config: form_config(),
        };
        let outcome = provider.authenticate(request.clone()).await.unwrap();
        assert_eq!(outcome, FormAuthenticationOutcome::Skipped(request));
    }

    #[tokio::test]
    async fn applies_configured_credential_encodings() {
        let mut config = form_config();
        config.username_encrypt_type = Some(FormEncryptType::Base64);
        config.password_encrypt_type = Some(FormEncryptType::Base64);
        let authorization_service = Arc::new(StubAuthorizationService {
            calls: Mutex::new(Vec::new()),
            result: Some(Ok(account())),
        });
        let provider = new_provider(authorization_service);
        let outcome = provider
            .authenticate(FormRequestAuthenticationToken {
                principal: Some(principal()),
                config: config.clone(),
            })
            .await
            .unwrap();
        let FormAuthenticationOutcome::Authenticated(token) = outcome else {
            panic!("expected authenticated outcome");
        };
        assert_eq!(token.account_username, "YWNjb3VudA==");
        assert_eq!(token.account_credential, "c2VjcmV0");

        let key = crypto::generate_aes_key();
        config.username_encrypt_type = Some(FormEncryptType::Aes);
        config.username_encrypt_key = Some(key.clone());
        let authorization_service = Arc::new(StubAuthorizationService {
            calls: Mutex::new(Vec::new()),
            result: Some(Ok(account())),
        });
        let provider = new_provider(authorization_service);
        let outcome = provider
            .authenticate(FormRequestAuthenticationToken {
                principal: Some(principal()),
                config,
            })
            .await
            .unwrap();
        let FormAuthenticationOutcome::Authenticated(token) = outcome else {
            panic!("expected authenticated outcome");
        };
        assert_eq!(
            crypto::aes_gcm_decrypt(&token.account_username, &key).unwrap(),
            "account"
        );
    }

    #[tokio::test]
    async fn applies_md5_credential_encodings() {
        for password_encoding in [true, false] {
            let mut config = form_config();
            if password_encoding {
                config.password_encrypt_type = Some(FormEncryptType::Md5);
            } else {
                config.username_encrypt_type = Some(FormEncryptType::Md5);
            }
            let authorization_service = Arc::new(StubAuthorizationService {
                calls: Mutex::new(Vec::new()),
                result: Some(Ok(account())),
            });
            let provider = new_provider(authorization_service);
            let outcome = provider
                .authenticate(FormRequestAuthenticationToken {
                    principal: Some(principal()),
                    config,
                })
                .await
                .unwrap();
            let FormAuthenticationOutcome::Authenticated(token) = outcome else {
                panic!("expected authenticated outcome");
            };
            if password_encoding {
                assert_eq!("account", token.account_username);
                assert_eq!(crypto::md5_hex(b"secret"), token.account_credential);
            } else {
                assert_eq!(crypto::md5_hex(b"account"), token.account_username);
                assert_eq!("secret", token.account_credential);
            }
        }
    }

    #[tokio::test]
    async fn maps_missing_account_to_app_account_not_exist() {
        let authorization_service = Arc::new(StubAuthorizationService {
            calls: Mutex::new(Vec::new()),
            result: Some(Err(BrainIdException::detailed(
                "app_account_not_exist",
                "missing",
                404,
            ))),
        });
        let provider = new_provider(authorization_service);
        let error = provider
            .authenticate(FormRequestAuthenticationToken {
                principal: Some(principal()),
                config: form_config(),
            })
            .await
            .unwrap_err();
        assert_eq!(
            error.error.error_code,
            FormErrorCodes::APP_ACCOUNT_NOT_EXIST
        );
        assert_eq!(
            error.error.description.as_deref(),
            Some(Messages::get0("error.protocol.app_account_not_exist").as_str())
        );
        assert_eq!(error.error.uri.as_deref(), Some(FORM_ERROR_URI));
    }

    #[tokio::test]
    async fn maps_other_failures_to_server_error() {
        let authorization_service = Arc::new(StubAuthorizationService {
            calls: Mutex::new(Vec::new()),
            result: Some(Err(BrainIdException::detailed("boom", "boom", 500))),
        });
        let provider = new_provider(authorization_service);
        let error = provider
            .authenticate(FormRequestAuthenticationToken {
                principal: Some(principal()),
                config: form_config(),
            })
            .await
            .unwrap_err();
        assert_eq!(error.error.error_code, FormErrorCodes::SERVER_ERROR);
        assert_eq!(
            error.error.description.as_deref(),
            Some(Messages::get0("error.protocol.form.authentication_failed").as_str())
        );
        assert_eq!(error.error.uri.as_deref(), Some(FORM_ERROR_URI));

        let authorization_service = Arc::new(StubAuthorizationService {
            calls: Mutex::new(Vec::new()),
            result: Some(Ok(LoginAccount::default())),
        });
        let provider = new_provider(authorization_service);
        let error = provider
            .authenticate(FormRequestAuthenticationToken {
                principal: Some(principal()),
                config: form_config(),
            })
            .await
            .unwrap_err();
        assert_eq!(error.error.error_code, FormErrorCodes::SERVER_ERROR);
    }

    #[test]
    fn aes_secret_decoder_decrypts_only_non_blank_content() {
        let key = crypto::generate_aes_key();
        let encrypted = crypto::aes_gcm_encrypt("stored-secret", &key).unwrap();
        let decoder = AesSecretCredentialDecoder::new(key);
        assert_eq!(
            decoder.decrypt(Some(&encrypted)).unwrap().as_deref(),
            Some("stored-secret")
        );
        assert_eq!(decoder.decrypt(None).unwrap(), None);
        assert_eq!(decoder.decrypt(Some("   ")).unwrap(), None);
        assert!(decoder.decrypt(Some("invalid")).is_err());
    }
}
