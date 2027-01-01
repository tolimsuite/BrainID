use brainid_communal::enums::identitysource::IdentitySourceProvider;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use serde_json::Value;

pub fn secret_fields(provider: Option<IdentitySourceProvider>) -> &'static [&'static str] {
    match provider {
        Some(IdentitySourceProvider::Dingtalk) => &["appSecret", "aesKey", "token"],
        Some(IdentitySourceProvider::Feishu) => &["appSecret", "encryptKey", "verificationToken"],
        None => &[],
    }
}

/// Replaces stored secret fields with the shared mask placeholder on a read result.
/// Returns whether at least one secret field was present.
pub fn mask_secret_fields(provider: Option<IdentitySourceProvider>, value: &mut Value) -> bool {
    let Some(object) = value.as_object_mut() else {
        return false;
    };
    let mut any = false;
    for field in secret_fields(provider) {
        let present = object
            .get(*field)
            .and_then(Value::as_str)
            .is_some_and(|raw| !raw.trim().is_empty());
        if present {
            any = true;
            object.insert(
                (*field).to_string(),
                Value::String(crate::services::secret_mask::SECRET_MASK.to_string()),
            );
        }
    }
    any
}

/// Keeps previously stored secret fields when the request submits an empty or masked value.
///
/// `stored_raw` is the stored JSON text (encrypted at rest or legacy plaintext); the stored
/// value is copied verbatim and re-encrypted by `encrypt_config_json`.
pub fn preserve_secret_fields(
    provider: Option<IdentitySourceProvider>,
    incoming: &mut serde_json::Map<String, Value>,
    stored_raw: Option<&str>,
) {
    let stored: Option<Value> = stored_raw.and_then(|raw| serde_json::from_str(raw).ok());
    for field in secret_fields(provider) {
        let unchanged = crate::services::secret_mask::is_unchanged_secret(
            incoming.get(*field).and_then(Value::as_str),
        );
        if !unchanged {
            continue;
        }
        let stored_value = stored
            .as_ref()
            .and_then(|value| value.get(*field))
            .and_then(Value::as_str)
            .filter(|raw| !raw.trim().is_empty());
        match stored_value {
            Some(value) => {
                incoming.insert((*field).to_string(), Value::String(value.to_string()));
            }
            None => {
                incoming.remove(*field);
            }
        }
    }
}

fn parse_failed() -> BrainIdException {
    BrainIdException::new(Messages::get0("error.mgt.identity_source.parse_failed"))
}

fn decrypt_failed() -> BrainIdException {
    BrainIdException::new(Messages::get0(
        "error.mgt.identity_source.secret_decrypt_failed",
    ))
}

fn operation_failed() -> BrainIdException {
    BrainIdException::new(Messages::get0("error.mgt.common.operation_failed"))
}

/// Decrypts the configured secret fields in place. Versioned ciphertexts fail closed when the
/// master key is missing or authentication fails; unprefixed legacy plaintext values remain
/// readable so existing identity sources keep working until they are re-encrypted on save.
pub fn decrypt_json(
    provider: Option<IdentitySourceProvider>,
    value: &mut Value,
    aes_secret: Option<&str>,
) -> Result<(), BrainIdException> {
    let Some(object) = value.as_object_mut() else {
        return Ok(());
    };
    for field in secret_fields(provider) {
        let Some(Value::String(cipher)) = object.get_mut(*field) else {
            continue;
        };
        if cipher.trim().is_empty() {
            continue;
        }
        let plain = brainid_support::crypto::decrypt_stored_secret(cipher, aes_secret)
            .map_err(|_| decrypt_failed())?;
        *cipher = plain;
    }
    Ok(())
}

pub fn encrypt_json(
    provider: Option<IdentitySourceProvider>,
    value: &mut Value,
    aes_secret: Option<&str>,
) -> Result<(), BrainIdException> {
    let Some(secret) = aes_secret.filter(|secret| !secret.trim().is_empty()) else {
        return Err(operation_failed());
    };
    let Some(object) = value.as_object_mut() else {
        return Ok(());
    };
    for field in secret_fields(provider) {
        let Some(Value::String(plain)) = object.get(*field) else {
            continue;
        };
        if plain.trim().is_empty() {
            continue;
        }
        let encrypted = brainid_support::util::aes::encrypt(plain, secret)
            .map_err(|_| operation_failed())?
            .unwrap_or_default();
        object.insert((*field).to_string(), Value::String(encrypted));
    }
    Ok(())
}

/// Decrypts an identity provider OAuth configuration JSON document returned by MGT. The
/// `appSecret` field uses the same fail-closed versioned format with legacy plaintext tolerance.
pub fn decrypt_idp_config_json(
    raw: &str,
    aes_secret: Option<&str>,
) -> Result<Value, BrainIdException> {
    let mut value: Value = serde_json::from_str(raw).map_err(|_| parse_failed())?;
    let Some(object) = value.as_object_mut() else {
        return Ok(value);
    };
    if let Some(Value::String(secret_value)) = object.get("appSecret").cloned()
        && !secret_value.trim().is_empty()
    {
        let plain = brainid_support::crypto::decrypt_stored_secret(&secret_value, aes_secret)
            .map_err(|_| decrypt_failed())?;
        object.insert("appSecret".to_string(), Value::String(plain));
    }
    Ok(value)
}

/// Encrypts the `appSecret` field of an identity provider configuration before persistence.
/// A secret preserved from the previously stored document is kept verbatim; new or legacy
/// plaintext values are encrypted with the effective master key.
pub fn encrypt_idp_config_json(
    raw: &str,
    existing_raw: Option<&str>,
    aes_secret: Option<&str>,
) -> Result<String, BrainIdException> {
    let mut value: Value = serde_json::from_str(raw).map_err(|_| parse_failed())?;
    let existing_secret = existing_raw
        .and_then(|raw| serde_json::from_str::<Value>(raw).ok())
        .and_then(|value| {
            value
                .get("appSecret")
                .and_then(Value::as_str)
                .map(str::to_string)
        });
    if let Some(object) = value.as_object_mut()
        && let Some(Value::String(incoming)) = object.get("appSecret").cloned()
        && !incoming.trim().is_empty()
        && !(existing_secret.as_deref() == Some(incoming.as_str())
            && brainid_support::crypto::has_aes_gcm_version_prefix(&incoming))
    {
        let key = aes_secret
            .map(str::trim)
            .filter(|value| !value.is_empty())
            .ok_or_else(operation_failed)?;
        let plain = if brainid_support::crypto::has_aes_gcm_version_prefix(&incoming) {
            brainid_support::crypto::aes_gcm_decrypt(&incoming, key)
                .map_err(|_| decrypt_failed())?
        } else {
            match brainid_support::crypto::aes_gcm_decrypt(&incoming, key) {
                Ok(plain) => plain,
                Err(_) => incoming,
            }
        };
        let encrypted = brainid_support::util::aes::encrypt(&plain, key)
            .map_err(|_| operation_failed())?
            .unwrap_or_default();
        object.insert("appSecret".to_string(), Value::String(encrypted));
    }
    serde_json::to_string(&value).map_err(|_| {
        BrainIdException::new(Messages::get0("error.mgt.identity_source.serialize_failed"))
    })
}

pub fn parse_stored_json(
    raw: &str,
    provider: Option<IdentitySourceProvider>,
    aes_secret: Option<&str>,
) -> Result<Value, BrainIdException> {
    let mut value: Value = serde_json::from_str(raw).map_err(|_| parse_failed())?;
    decrypt_json(provider, &mut value, aes_secret)?;
    Ok(value)
}

pub fn encrypt_config_json(
    raw: &str,
    provider: Option<IdentitySourceProvider>,
    aes_secret: Option<&str>,
) -> Result<String, BrainIdException> {
    let mut value: Value = serde_json::from_str(raw).map_err(|_| parse_failed())?;
    decrypt_json(provider, &mut value, aes_secret)?;
    encrypt_json(provider, &mut value, aes_secret)?;
    serde_json::to_string(&value).map_err(|_| {
        BrainIdException::new(Messages::get0("error.mgt.identity_source.serialize_failed"))
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn identity_source_secrets_round_trip_and_plaintext_values_stay_readable() {
        let secret = brainid_support::util::aes::generate_key();
        let provider = Some(IdentitySourceProvider::Dingtalk);
        let plaintext = serde_json::json!({"appKey":"key","appSecret":"app-secret","aesKey":"aes-key","token":"token","corpId":"corp"});
        let mut stored = plaintext.clone();
        encrypt_json(provider, &mut stored, Some(&secret)).unwrap();
        assert_ne!(stored["appSecret"], plaintext["appSecret"]);
        assert_ne!(stored["aesKey"], plaintext["aesKey"]);
        assert_ne!(stored["token"], plaintext["token"]);
        let mut restored = stored.clone();
        decrypt_json(provider, &mut restored, Some(&secret)).unwrap();
        assert_eq!(restored, plaintext);
        let mut legacy_plaintext = plaintext.clone();
        decrypt_json(provider, &mut legacy_plaintext, Some(&secret)).unwrap();
        assert_eq!(legacy_plaintext, plaintext);
        let mut resaved: Value = serde_json::from_str(
            &encrypt_config_json(&stored.to_string(), provider, Some(&secret)).unwrap(),
        )
        .unwrap();
        decrypt_json(provider, &mut resaved, Some(&secret)).unwrap();
        assert_eq!(resaved, plaintext);
    }

    #[test]
    fn feishu_secret_fields_round_trip() {
        let secret = brainid_support::util::aes::generate_key();
        let provider = Some(IdentitySourceProvider::Feishu);
        let plaintext = serde_json::json!({"appId":"app","appSecret":"app-secret","encryptKey":"encrypt-key","verificationToken":"verify-token"});
        let mut stored = plaintext.clone();
        encrypt_json(provider, &mut stored, Some(&secret)).unwrap();
        let mut restored = stored.clone();
        decrypt_json(provider, &mut restored, Some(&secret)).unwrap();
        assert_eq!(restored, plaintext);
    }

    #[test]
    fn mask_and_preserve_helpers_round_trip_secret_fields() {
        let secret = brainid_support::util::aes::generate_key();
        let provider = Some(IdentitySourceProvider::Dingtalk);
        let plaintext = serde_json::json!({"appKey":"key","appSecret":"app-secret","aesKey":"aes-key","token":"token","corpId":"corp"});
        let mut stored = plaintext.clone();
        encrypt_json(provider, &mut stored, Some(&secret)).unwrap();
        // Masking a read result never reveals the stored secret.
        let mut masked = stored.clone();
        assert!(mask_secret_fields(provider, &mut masked));
        assert_eq!(
            masked["appSecret"],
            crate::services::secret_mask::SECRET_MASK
        );
        assert_eq!(masked["aesKey"], crate::services::secret_mask::SECRET_MASK);
        // Saving with masked/empty values keeps the stored secret.
        let mut incoming = serde_json::json!({"appKey":"key","appSecret":crate::services::secret_mask::SECRET_MASK,"aesKey":"","corpId":"corp"});
        preserve_secret_fields(
            provider,
            incoming.as_object_mut().unwrap(),
            Some(&stored.to_string()),
        );
        let reencrypted =
            encrypt_config_json(&incoming.to_string(), provider, Some(&secret)).unwrap();
        let mut restored: Value = serde_json::from_str(&reencrypted).unwrap();
        decrypt_json(provider, &mut restored, Some(&secret)).unwrap();
        assert_eq!(restored["appSecret"], "app-secret");
        assert_eq!(restored["aesKey"], "aes-key");
        assert_eq!(restored["token"], "token");
        // Supplying a new secret replaces the stored one.
        let mut replaced = serde_json::json!({"appKey":"key","appSecret":"new-secret","aesKey":"aes-key","token":"token"});
        preserve_secret_fields(
            provider,
            replaced.as_object_mut().unwrap(),
            Some(&stored.to_string()),
        );
        let mut restored_new: Value = serde_json::from_str(
            &encrypt_config_json(&replaced.to_string(), provider, Some(&secret)).unwrap(),
        )
        .unwrap();
        decrypt_json(provider, &mut restored_new, Some(&secret)).unwrap();
        assert_eq!(restored_new["appSecret"], "new-secret");
    }

    #[test]
    fn versioned_identity_source_secrets_fail_closed_when_the_key_is_wrong_or_missing() {
        let secret = brainid_support::util::aes::generate_key();
        let provider = Some(IdentitySourceProvider::Dingtalk);
        let plaintext = serde_json::json!({"appKey":"key","appSecret":"app-secret"});
        let mut stored = plaintext.clone();
        encrypt_json(provider, &mut stored, Some(&secret)).unwrap();
        assert!(stored["appSecret"].as_str().unwrap().starts_with("v1:"));
        let mut wrong_key = stored.clone();
        assert!(decrypt_json(provider, &mut wrong_key, Some("invalid-key")).is_err());
        let mut missing_key = stored.clone();
        assert!(decrypt_json(provider, &mut missing_key, None).is_err());
        // Legacy plaintext remains readable and is upgraded on save.
        let mut legacy = serde_json::json!({"appKey":"key","appSecret":"app-secret"});
        decrypt_json(provider, &mut legacy, None).unwrap();
        assert_eq!(legacy["appSecret"], "app-secret");
    }

    #[test]
    fn idp_config_app_secret_round_trips_and_fails_closed() {
        let secret = brainid_support::util::aes::generate_key();
        let raw = serde_json::json!({"appKey":"key","appSecret":"idp-secret","corpId":"corp"})
            .to_string();
        let encrypted = encrypt_idp_config_json(&raw, None, Some(&secret)).unwrap();
        let parsed: Value = serde_json::from_str(&encrypted).unwrap();
        assert!(parsed["appSecret"].as_str().unwrap().starts_with("v1:"));
        let decrypted = decrypt_idp_config_json(&encrypted, Some(&secret)).unwrap();
        assert_eq!(decrypted["appSecret"], "idp-secret");
        // Legacy plaintext is tolerated and encrypted on save.
        let legacy = encrypt_idp_config_json(&raw, None, Some(&secret)).unwrap();
        let legacy_value: Value = serde_json::from_str(&legacy).unwrap();
        assert!(
            legacy_value["appSecret"]
                .as_str()
                .unwrap()
                .starts_with("v1:")
        );
        let plaintext = decrypt_idp_config_json(&raw, Some(&secret)).unwrap();
        assert_eq!(plaintext["appSecret"], "idp-secret");
        // Preserving an existing ciphertext does not double-encrypt it.
        let mut incoming: Value = serde_json::from_str(&encrypted).unwrap();
        incoming["corpId"] = Value::String("corp-2".to_string());
        let preserved =
            encrypt_idp_config_json(&incoming.to_string(), Some(&encrypted), Some(&secret))
                .unwrap();
        let preserved_value: Value = serde_json::from_str(&preserved).unwrap();
        assert_eq!(preserved_value["appSecret"], parsed["appSecret"]);
        assert_eq!(
            decrypt_idp_config_json(&preserved, Some(&secret)).unwrap()["appSecret"],
            "idp-secret"
        );
        // Wrong key and invalid version fail closed.
        assert!(
            decrypt_idp_config_json(
                &encrypted,
                Some(&brainid_support::util::aes::generate_key())
            )
            .is_err()
        );
        assert!(decrypt_idp_config_json(&encrypted, None).is_err());
    }
}
