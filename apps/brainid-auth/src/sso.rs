use std::collections::BTreeMap;
use std::sync::Arc;

use brainid_bd_token::core::BdTokenDao;
use brainid_bd_token::core::sso::RequestSign;
use brainid_core::context::ServerProperties;
use chrono::Utc;
use url::Url;

pub const SSO_TICKET_CHECK_SECRET_ENV: &str = "BRAINID_SSO_TICKET_CHECK_SECRET";
pub const SSO_TICKET_CHECK_WINDOW_SECONDS_ENV: &str = "BRAINID_SSO_TICKET_CHECK_WINDOW_SECONDS";
pub const SSO_TICKET_CHECK_WINDOW_SECONDS_DEFAULT: i64 = 300;

pub fn sso_ticket_check_secret() -> Option<String> {
    brainid_support::config::var(SSO_TICKET_CHECK_SECRET_ENV)
        .ok()
        .map(|value| value.trim().to_string())
        .filter(|value| !value.is_empty())
}

pub fn sso_ticket_check_window_seconds() -> i64 {
    brainid_support::config::var(SSO_TICKET_CHECK_WINDOW_SECONDS_ENV)
        .ok()
        .and_then(|value| value.trim().parse::<i64>().ok())
        .filter(|value| *value > 0)
        .unwrap_or(SSO_TICKET_CHECK_WINDOW_SECONDS_DEFAULT)
}

pub fn sso_ticket_check_signer(
    secret: &str,
    window_seconds: i64,
    dao: Arc<BdTokenDao>,
) -> RequestSign {
    RequestSign::new(secret, window_seconds).with_dao(dao)
}

pub fn internal_service_urls(server: &ServerProperties) -> Vec<String> {
    let mut urls = Vec::new();
    for (base, client) in [
        (&server.mgt_public_base_url, "mgt"),
        (&server.uc_public_base_url, "uc"),
    ] {
        let base = base.trim().trim_end_matches('/');
        if !base.is_empty() {
            urls.push(format!("{base}/login/oauth2/code/{client}"));
        }
    }
    urls
}

pub async fn service_url_is_allowed(
    pool: &sqlx::PgPool,
    server: &ServerProperties,
    service: &str,
) -> Result<bool, sqlx::Error> {
    if service.trim().is_empty() {
        return Ok(false);
    }
    if internal_service_urls(server)
        .iter()
        .any(|allowed| allowed == service)
    {
        return Ok(true);
    }
    sqlx::query_scalar::<_, bool>(
        "SELECT EXISTS (SELECT 1 FROM brainid_app_oidc_config oc JOIN brainid_app a ON a.id_ = oc.app_id CROSS JOIN LATERAL jsonb_array_elements_text(COALESCE(oc.redirect_uris::jsonb, '[]'::jsonb)) AS allowed(uri) WHERE allowed.uri = $1 AND a.is_enabled = TRUE AND (a.is_deleted IS NULL OR a.is_deleted = FALSE) AND (oc.is_deleted IS NULL OR oc.is_deleted = FALSE))",
    )
    .bind(service)
    .fetch_one(pool)
    .await
}

pub fn append_ticket_to_service(service: &str, ticket: &str) -> Option<String> {
    append_ticket_with_state_to_service(service, ticket, None)
}

pub const PROVIDER_SESSION_HASH_PARAM: &str = "provider_session_hash";

pub fn append_ticket_with_state_to_service(
    service: &str,
    ticket: &str,
    state: Option<&str>,
) -> Option<String> {
    append_ticket_with_state_and_provider_hash_to_service(service, ticket, state, None)
}

pub fn append_ticket_with_state_and_provider_hash_to_service(
    service: &str,
    ticket: &str,
    state: Option<&str>,
    provider_session_hash: Option<&str>,
) -> Option<String> {
    let mut url = Url::parse(service).ok()?;
    if url.fragment().is_some() {
        return None;
    }
    url.query_pairs_mut().append_pair("ticket", ticket);
    if let Some(state) = state.filter(|value| !value.is_empty()) {
        url.query_pairs_mut().append_pair("state", state);
    }
    if let Some(provider_session_hash) = provider_session_hash.filter(|value| !value.is_empty()) {
        url.query_pairs_mut()
            .append_pair(PROVIDER_SESSION_HASH_PARAM, provider_session_hash);
    }
    Some(url.to_string())
}

pub fn ticket_check_response(
    signer: &RequestSign,
    login_id: &str,
) -> Result<serde_json::Value, String> {
    let mut params = BTreeMap::new();
    params.insert("login_id".to_string(), login_id.to_string());
    params.insert("timestamp".to_string(), Utc::now().timestamp().to_string());
    params.insert(
        "nonce".to_string(),
        uuid::Uuid::new_v4().simple().to_string(),
    );
    let sign = signer
        .sign_params(&params)
        .map_err(|error| error.to_string())?;
    params.insert("sign".to_string(), sign);
    serde_json::to_value(params).map_err(|error| error.to_string())
}

#[cfg(test)]
mod tests {
    use super::*;
    use bd_token_storage_memory::MemoryStorage;
    use brainid_bd_token::core::BdTokenConfig;

    fn signer(secret: &str) -> (RequestSign, Arc<BdTokenDao>) {
        let storage = Arc::new(MemoryStorage::new());
        let dao = Arc::new(BdTokenDao::new(storage, Arc::new(BdTokenConfig::default())));
        (sso_ticket_check_signer(secret, 300, dao.clone()), dao)
    }

    #[test]
    fn internal_service_urls_use_configured_public_bases() {
        let server = ServerProperties {
            mgt_public_base_url: "https://mgt.example/base/".into(),
            uc_public_base_url: "https://uc.example".into(),
            ..Default::default()
        };
        assert_eq!(
            internal_service_urls(&server),
            vec![
                "https://mgt.example/base/login/oauth2/code/mgt".to_string(),
                "https://uc.example/login/oauth2/code/uc".to_string(),
            ]
        );
    }

    #[test]
    fn appends_ticket_and_keeps_the_service_query() {
        let location =
            append_ticket_to_service("https://app.example/callback?state=abc", "ticket-1")
                .expect("ticket appended");
        let parsed = Url::parse(&location).expect("url");
        let pairs: Vec<(String, String)> = parsed.query_pairs().into_owned().collect();
        assert!(pairs.contains(&("state".to_string(), "abc".to_string())));
        assert!(pairs.contains(&("ticket".to_string(), "ticket-1".to_string())));
        assert!(append_ticket_to_service("https://app.example/cb#fragment", "t").is_none());
    }

    #[test]
    fn appends_ticket_and_round_trips_an_opaque_state() {
        let location = append_ticket_with_state_to_service(
            "https://uc.example/login/oauth2/code/uc",
            "ticket-1",
            Some("state with & symbols"),
        )
        .expect("ticket url");
        let parsed = Url::parse(&location).expect("url");
        let pairs: Vec<(String, String)> = parsed.query_pairs().into_owned().collect();
        assert!(pairs.contains(&("ticket".to_string(), "ticket-1".to_string())));
        assert!(pairs.contains(&("state".to_string(), "state with & symbols".to_string())));
        let no_state = append_ticket_with_state_to_service("https://app.example/cb", "t", None)
            .expect("ticket url");
        assert!(!no_state.contains("state="));
        let with_provider = append_ticket_with_state_and_provider_hash_to_service(
            "https://uc.example/login/oauth2/code/uc",
            "ticket-1",
            Some("state"),
            Some("provider-session-hash"),
        )
        .expect("ticket url");
        let pairs: Vec<(String, String)> = Url::parse(&with_provider)
            .expect("url")
            .query_pairs()
            .into_owned()
            .collect();
        assert!(pairs.contains(&(
            PROVIDER_SESSION_HASH_PARAM.to_string(),
            "provider-session-hash".to_string()
        )));
    }

    #[test]
    fn signed_ticket_check_response_verifies_and_detects_tampering() {
        let (signer, _dao) = signer("ticket-secret");
        let body = ticket_check_response(&signer, "user-1").expect("signed response");
        assert_eq!(body["login_id"], "user-1");
        let params: BTreeMap<String, String> =
            serde_json::from_value(body.clone()).expect("response map");
        let sign = params.get("sign").cloned().expect("response sign");
        futures::executor::block_on(signer.verify_params(&params, &sign)).expect("signature");
        let mut tampered = params.clone();
        tampered.insert("login_id".into(), "user-2".into());
        assert!(futures::executor::block_on(signer.verify_params(&tampered, &sign)).is_err());
    }
}
