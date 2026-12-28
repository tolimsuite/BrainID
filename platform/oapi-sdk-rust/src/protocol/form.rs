use std::collections::HashMap;

use serde_json::{Map, Value};

use crate::auth::BrainIDAuth;
use crate::crypto::random_url_token;
use crate::error::BrainIDError;
use crate::model::{CallbackResult, LoginStart};
use crate::protocol::save_protocol_session;

/// Build the Form protocol unified login URL.
pub(crate) async fn start_login(
    auth: &BrainIDAuth,
    _redirect_after: Option<&str>,
) -> Result<LoginStart, BrainIDError> {
    let state = random_url_token();
    let url = format!(
        "{}/connect/{}/login",
        auth.config.auth_base_url.trim_end_matches('/'),
        auth.config.app_code
    );
    Ok(LoginStart { url, state })
}

/// Accept the Form protocol callback parameters and establish a local session.
pub(crate) async fn handle_callback(
    auth: &BrainIDAuth,
    params: &HashMap<String, String>,
) -> Result<CallbackResult, BrainIDError> {
    let config = &auth.config;
    let username_field = config.form_username_field();
    let password_field = config.form_password_field();
    let subject_field = config.form_subject_field();
    if username_field == password_field {
        return Err(BrainIDError::InvalidRequest(
            "invalid form field configuration".to_string(),
        ));
    }

    let username = params
        .get(&username_field)
        .map(|value| value.trim())
        .filter(|value| !value.is_empty())
        .ok_or_else(|| {
            BrainIDError::InvalidRequest(format!("missing {username_field}"))
        })?
        .to_string();

    let subject_value = if !subject_field.is_empty() && subject_field != password_field {
        params
            .get(&subject_field)
            .map(|value| value.trim())
            .filter(|value| !value.is_empty())
            .map(str::to_string)
            .unwrap_or_else(|| username.clone())
    } else {
        username.clone()
    };

    let mut claims: Map<String, Value> = Map::new();
    for (key, value) in params {
        if key == &password_field {
            continue;
        }
        claims.insert(key.clone(), Value::String(value.clone()));
    }
    claims.insert("sub".to_string(), Value::String(subject_value.clone()));
    claims.insert("username".to_string(), Value::String(username));

    save_protocol_session(
        auth,
        subject_value,
        None,
        String::new(),
        String::new(),
        None,
        claims,
        "/".to_string(),
    )
    .await
}
