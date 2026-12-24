use brainid_communal::enums::identitysource::IdentitySourceProvider;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use serde_json::Value;

fn secret_fields(provider: Option<IdentitySourceProvider>) -> &'static [&'static str] {
    match provider {
        Some(IdentitySourceProvider::Dingtalk) => &["appSecret", "aesKey", "token"],
        Some(IdentitySourceProvider::Feishu) => &["appSecret", "encryptKey", "verificationToken"],
        None => &[],
    }
}

fn parse_failed() -> BrainIdException {
    BrainIdException::new(Messages::get0("error.mgt.identity_source.parse_failed"))
}

/// Mirrors Java's `@JsonPropertyEncrypt` deserialization on stored identity-source configs.
/// Current Rust releases stored these fields as plaintext, so values that do not decrypt are
/// kept unchanged and will be encrypted on the next save.
pub fn decrypt_json(
    provider: Option<IdentitySourceProvider>,
    value: &mut Value,
    aes_secret: Option<&str>,
) -> Result<(), BrainIdException> {
    let Some(secret) = aes_secret.filter(|secret| !secret.trim().is_empty()) else {
        return Ok(());
    };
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
        if let Ok(Some(plain)) = brainid_support::util::aes::decrypt(cipher, secret) {
            *cipher = plain;
        }
    }
    Ok(())
}

/// Mirrors Java's `@JsonPropertyEncrypt` serialization when persisting identity-source configs.
pub fn encrypt_json(
    provider: Option<IdentitySourceProvider>,
    value: &mut Value,
    aes_secret: Option<&str>,
) -> Result<(), BrainIdException> {
    let Some(secret) = aes_secret.filter(|secret| !secret.trim().is_empty()) else {
        return Err(BrainIdException::new(Messages::get0(
            "error.mgt.common.operation_failed",
        )));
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
            .map_err(|_| {
                BrainIdException::new(Messages::get0("error.mgt.common.operation_failed"))
            })?
            .unwrap_or_default();
        object.insert((*field).to_string(), Value::String(encrypted));
    }
    Ok(())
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
}
