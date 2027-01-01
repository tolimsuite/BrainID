use std::collections::HashMap;

use reqwest::header::ACCEPT;
use roxmltree::Node;
use serde_json::{Map, Value};
use url::form_urlencoded;

use crate::auth::{BrainIDAuth, new_pending_login, pending_cookie_hash};
use crate::crypto::random_url_token;
use crate::crypto::xml_security::parse_xml_document;
use crate::error::BrainIDError;
use crate::model::{CallbackResult, LoginStart};
use crate::protocol::save_protocol_session;

/// Build the CAS unified login URL.
pub(crate) async fn start_login(
    auth: &BrainIDAuth,
    _redirect_after: Option<&str>,
) -> Result<LoginStart, BrainIDError> {
    let state = random_url_token();
    let pending = new_pending_login(
        state.clone(),
        String::new(),
        String::new(),
        "/".to_string(),
        auth.now(),
        String::new(),
    );
    auth.pending_login_store
        .save_pending_login(pending, auth.config.pending_login_ttl_seconds)
        .await?;
    let service = auth.config.cas_service_url();
    let query = {
        let mut serializer = form_urlencoded::Serializer::new(String::new());
        serializer.append_pair("service", &service);
        serializer.finish()
    };
    let url = format!(
        "{}/connect/{}/login?{}",
        auth.config.auth_base_url.trim_end_matches('/'),
        auth.config.app_code,
        query
    );
    Ok(LoginStart { url, state })
}

/// Validate a CAS service ticket and establish a local session.
pub(crate) async fn handle_callback(
    auth: &BrainIDAuth,
    params: &HashMap<String, String>,
    login_state_cookie: Option<&str>,
) -> Result<CallbackResult, BrainIDError> {
    let ticket = params
        .get("ticket")
        .map(|value| value.trim())
        .filter(|value| !value.is_empty())
        .ok_or_else(|| BrainIDError::InvalidRequest("missing ticket".to_string()))?;
    let cookie_hash = pending_cookie_hash(login_state_cookie).ok_or_else(|| {
        BrainIDError::InvalidRequest("missing login state cookie".to_string())
    })?;
    let pending = auth
        .pending_login_store
        .consume_pending_login_by_state_cookie_hash(&cookie_hash)
        .await?
        .ok_or_else(|| {
            BrainIDError::InvalidRequest("missing or expired login state".to_string())
        })?;
    let redirect_after = if pending.redirect_after.is_empty() {
        "/".to_string()
    } else {
        pending.redirect_after
    };
    let service = auth.config.cas_service_url();
    let query = {
        let mut serializer = form_urlencoded::Serializer::new(String::new());
        serializer.append_pair("service", &service);
        serializer.append_pair("ticket", ticket);
        serializer.finish()
    };
    let url = format!("{}?{}", auth.config.cas_service_validate_endpoint(), query);
    let response = auth
        .http
        .get(url)
        .header(ACCEPT, "application/xml")
        .send()
        .await
        .map_err(|error| {
            BrainIDError::ServerError(format!("CAS serviceValidate request failed: {error}"))
        })?;
    let status = response.status();
    if !status.is_success() {
        return Err(BrainIDError::ServerError(format!(
            "CAS serviceValidate returned HTTP {}",
            status.as_u16()
        )));
    }
    let xml = response.text().await.map_err(|error| {
        BrainIDError::ServerError(format!("failed to read CAS response: {error}"))
    })?;
    let (subject, claims) = parse_cas_success(&xml)?;
    save_protocol_session(
        auth,
        subject,
        None,
        String::new(),
        String::new(),
        None,
        claims,
        redirect_after,
    )
    .await
}

fn element_text(node: Node<'_, '_>) -> String {
    node.descendants()
        .filter(|child| child.is_text())
        .filter_map(|child| child.text())
        .collect::<String>()
}

fn parse_cas_success(xml: &str) -> Result<(String, Map<String, Value>), BrainIDError> {
    let document = parse_xml_document(xml)
        .map_err(|_| BrainIDError::InvalidToken("invalid CAS response XML".to_string()))?;
    let root = document.root_element();
    if root.tag_name().name() != "serviceResponse" {
        return Err(BrainIDError::InvalidToken(
            "invalid CAS serviceResponse".to_string(),
        ));
    }
    if root.descendants().any(|node| {
        node.is_element() && node.tag_name().name() == "authenticationFailure"
    }) {
        return Err(BrainIDError::InvalidToken(
            "CAS authentication failed".to_string(),
        ));
    }
    let success = root
        .children()
        .find(|node| node.is_element() && node.tag_name().name() == "authenticationSuccess")
        .ok_or_else(|| BrainIDError::InvalidToken("missing CAS authenticationSuccess".to_string()))?;
    let cas_user = success
        .children()
        .find(|node| node.is_element() && node.tag_name().name() == "user")
        .map(element_text)
        .map(|value| value.trim().to_string())
        .unwrap_or_default();

    let mut attributes: HashMap<String, String> = HashMap::new();
    if let Some(attributes_node) = success
        .children()
        .find(|node| node.is_element() && node.tag_name().name() == "attributes")
    {
        for child in attributes_node.children().filter(|node| node.is_element()) {
            let key = child.tag_name().name().to_string();
            let value = element_text(child).trim().to_string();
            attributes.entry(key).or_insert(value);
        }
    }

    let user_id = attributes
        .get("userId")
        .map(|value| value.trim())
        .filter(|value| !value.is_empty())
        .map(str::to_string);
    let username_attr = attributes
        .get("username")
        .map(|value| value.trim())
        .filter(|value| !value.is_empty())
        .map(str::to_string);
    let subject = user_id.unwrap_or_else(|| cas_user.clone());
    if subject.is_empty() {
        return Err(BrainIDError::InvalidToken(
            "missing CAS user".to_string(),
        ));
    }
    let username = username_attr.unwrap_or_else(|| cas_user.clone());

    let mut claims: Map<String, Value> = Map::new();
    for (key, value) in &attributes {
        claims.insert(key.clone(), Value::String(value.clone()));
    }
    claims.insert("sub".to_string(), Value::String(subject.clone()));
    claims.insert("username".to_string(), Value::String(username.clone()));
    claims.insert(
        "preferred_username".to_string(),
        Value::String(username),
    );
    claims.insert("cas_user".to_string(), Value::String(cas_user));
    if let Some(display_name) = attributes
        .get("displayName")
        .map(|value| value.trim())
        .filter(|value| !value.is_empty())
    {
        claims.insert("name".to_string(), Value::String(display_name.to_string()));
    }
    if let Some(email) = attributes
        .get("email")
        .map(|value| value.trim())
        .filter(|value| !value.is_empty())
    {
        claims.insert("email".to_string(), Value::String(email.to_string()));
    }
    if let Some(phone) = attributes
        .get("phone")
        .map(|value| value.trim())
        .filter(|value| !value.is_empty())
    {
        claims.insert("phone".to_string(), Value::String(phone.to_string()));
    }
    Ok((subject, claims))
}
