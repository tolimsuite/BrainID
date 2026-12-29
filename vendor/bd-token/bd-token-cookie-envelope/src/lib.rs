use base64::Engine;
use bd_token_adapter::context::{BdRequest, BdResponse};

pub const SESSION_COOKIE_NAME: &str = "__Secure-Session-Cookie-44wiygwj";

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct CookieEnvelopeOptions {
    pub cookie_slot: String,

    pub cookie_secure: bool,

    pub cookie_domain: Option<String>,

    pub cookie_same_site: String,
}

impl Default for CookieEnvelopeOptions {
    fn default() -> Self {
        Self {
            cookie_slot: "auth".to_string(),
            cookie_secure: true,
            cookie_domain: None,
            cookie_same_site: "none".to_string(),
        }
    }
}

#[derive(Debug, Clone)]
pub struct CookieEnvelope {
    options: CookieEnvelopeOptions,
}

impl CookieEnvelope {
    pub fn new(options: CookieEnvelopeOptions) -> Self {
        Self { options }
    }

    pub fn options(&self) -> &CookieEnvelopeOptions {
        &self.options
    }

    pub fn value(&self, session_id: &str) -> String {
        encode_slots(&[(self.options.cookie_slot.clone(), session_id.to_string())])
    }

    pub fn parse(&self, value: &str) -> Option<String> {
        parse_for_slot(value, &self.options.cookie_slot)
    }

    pub fn header(&self, cookie_header: &str, session_id: &str) -> String {
        let slots = self.slots(cookie_header, session_id);
        let cookie_value = if slots.is_empty() {
            String::new()
        } else {
            encode_slots(&slots)
        };
        let mut value = format!("{SESSION_COOKIE_NAME}={cookie_value}; Path=/");
        if slots.is_empty() {
            value.push_str("; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT");
        }
        if let Some(domain) = &self.options.cookie_domain {
            value.push_str(&format!("; Domain={domain}"));
        }
        // __Secure- cookies are discarded by browsers unless the Secure attribute is present.
        value.push_str("; Secure");
        value.push_str(&format!(
            "; HttpOnly; SameSite={}",
            self.options.cookie_same_site
        ));
        value
    }

    pub fn slots(&self, cookie_header: &str, session_id: &str) -> Vec<(String, String)> {
        let mut slots = match cookie_value(cookie_header, SESSION_COOKIE_NAME) {
            Some(value) if value.starts_with("v1.") => decode_slots(&value).unwrap_or_default(),
            Some(value) if !value.is_empty() => {
                vec![(self.options.cookie_slot.clone(), value)]
            }
            _ => Vec::new(),
        };
        if let Some(legacy) = legacy_slot(&self.options.cookie_slot) {
            slots.retain(|(slot, _)| slot != legacy);
        }
        if session_id.is_empty() {
            slots.retain(|(slot, _)| slot != &self.options.cookie_slot);
        } else if let Some(existing) = slots
            .iter_mut()
            .find(|(slot, _)| slot == &self.options.cookie_slot)
        {
            existing.1 = session_id.to_string();
        } else {
            slots.push((self.options.cookie_slot.clone(), session_id.to_string()));
        }
        slots
    }

    pub fn read_request<R: BdRequest + ?Sized>(&self, request: &R) -> Option<String> {
        let value = request.get_cookie(SESSION_COOKIE_NAME)?;
        self.parse(&value)
    }

    pub fn write_response<R: BdResponse + ?Sized>(
        &self,
        response: &mut R,
        cookie_header: &str,
        session_id: &str,
    ) {
        response.append_header("Set-Cookie", &self.header(cookie_header, session_id));
    }
}

pub fn cookie_value(cookie_header: &str, name: &str) -> Option<String> {
    for part in cookie_header.split(';') {
        let part = part.trim();
        let Some((key, value)) = part.split_once('=') else {
            continue;
        };
        if key.trim() == name {
            return Some(value.trim().to_string());
        }
    }
    None
}

pub fn decode_slots(value: &str) -> Option<Vec<(String, String)>> {
    let rest = value.strip_prefix("v1.")?;
    let decoded = base64::engine::general_purpose::URL_SAFE_NO_PAD
        .decode(rest)
        .ok()?;
    let text = String::from_utf8(decoded).ok()?;
    let mut slots: Vec<(String, String)> = Vec::new();
    for entry in text.split('&') {
        let (slot, session_id) = entry.split_once('=')?;
        if slot.is_empty() || session_id.is_empty() {
            return None;
        }
        match slots.iter_mut().find(|(name, _)| name == slot) {
            Some(existing) => existing.1 = session_id.to_string(),
            None => slots.push((slot.to_string(), session_id.to_string())),
        }
    }
    Some(slots)
}

pub fn encode_slots(slots: &[(String, String)]) -> String {
    let raw = slots
        .iter()
        .map(|(slot, session_id)| format!("{slot}={session_id}"))
        .collect::<Vec<_>>()
        .join("&");
    format!(
        "v1.{}",
        base64::engine::general_purpose::URL_SAFE_NO_PAD.encode(raw.as_bytes())
    )
}

pub fn parse_slot(value: &str, slot: &str) -> Option<String> {
    let entries = decode_slots(value)?;
    entries
        .into_iter()
        .find(|(name, _)| name == slot)
        .map(|(_, session_id)| session_id)
}

pub fn parse_for_slot(value: &str, slot: &str) -> Option<String> {
    parse_slot(value, slot)
        .or_else(|| legacy_slot(slot).and_then(|legacy| parse_slot(value, legacy)))
}

pub fn legacy_slot(slot: &str) -> Option<&'static str> {
    match slot {
        "uc" => Some("portal"),
        _ => None,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn options(slot: &str) -> CookieEnvelopeOptions {
        CookieEnvelopeOptions {
            cookie_slot: slot.to_string(),
            ..CookieEnvelopeOptions::default()
        }
    }

    #[test]
    fn session_cookie_header_replaces_own_slot_and_keeps_other_applications() {
        let envelope = CookieEnvelope::new(options("auth"));
        let existing = encode_slots(&[
            ("uc".to_string(), "uc-session".to_string()),
            ("auth".to_string(), "old-session".to_string()),
        ]);
        let header = format!("other=1; {SESSION_COOKIE_NAME}={existing}");
        let cookie = envelope.header(&header, "new-session");
        let value = cookie
            .split(';')
            .next()
            .and_then(|pair| pair.split_once('='))
            .map(|(_, value)| value)
            .unwrap();
        assert_eq!(
            decode_slots(value).unwrap(),
            vec![
                ("uc".to_string(), "uc-session".to_string()),
                ("auth".to_string(), "new-session".to_string()),
            ]
        );
        assert!(!cookie.contains("Max-Age=0"));
        assert_eq!(envelope.parse(value).as_deref(), Some("new-session"));
    }

    #[test]
    fn session_cookie_header_appends_slot_for_a_new_application() {
        let envelope = CookieEnvelope::new(options("mgt"));
        let existing = encode_slots(&[("uc".to_string(), "uc-session".to_string())]);
        let header = format!("{SESSION_COOKIE_NAME}={existing}");
        let cookie = envelope.header(&header, "sso-session");
        let value = cookie.split(';').next().unwrap().split_once('=').unwrap().1;
        assert_eq!(
            decode_slots(value).unwrap(),
            vec![
                ("uc".to_string(), "uc-session".to_string()),
                ("mgt".to_string(), "sso-session".to_string()),
            ]
        );
    }

    #[test]
    fn empty_session_id_removes_only_own_slot() {
        let envelope = CookieEnvelope::new(options("auth"));
        let existing = encode_slots(&[
            ("auth".to_string(), "auth-session".to_string()),
            ("uc".to_string(), "uc-session".to_string()),
        ]);
        let header = format!("{SESSION_COOKIE_NAME}={existing}");
        let cookie = envelope.header(&header, "");
        assert!(cookie.starts_with(&format!("{SESSION_COOKIE_NAME}=v1.")));
        assert!(!cookie.contains("Max-Age=0"));
        let value = cookie.split(';').next().unwrap().split_once('=').unwrap().1;
        assert_eq!(
            decode_slots(value).unwrap(),
            vec![("uc".to_string(), "uc-session".to_string())]
        );
        assert_eq!(envelope.parse(value), None);
    }

    #[test]
    fn clears_the_cookie_when_no_slots_remain() {
        let envelope = CookieEnvelope::new(options("auth"));
        let existing = envelope.value("only-session");
        let header = format!("{SESSION_COOKIE_NAME}={existing}");
        let cookie = envelope.header(&header, "");
        assert!(cookie.starts_with(&format!("{SESSION_COOKIE_NAME}=; Path=/; Max-Age=0")));
        assert!(cookie.contains("HttpOnly"));
    }

    #[test]
    fn reads_the_legacy_uc_portal_slot() {
        let legacy = encode_slots(&[
            ("portal".to_string(), "legacy-session".to_string()),
            ("auth".to_string(), "auth-session".to_string()),
        ]);
        assert_eq!(
            parse_for_slot(&legacy, "uc").as_deref(),
            Some("legacy-session")
        );
        assert_eq!(
            parse_for_slot(&legacy, "auth").as_deref(),
            Some("auth-session")
        );
        assert_eq!(parse_for_slot(&legacy, "mgt"), None);
    }

    #[test]
    fn moves_the_legacy_uc_slot_to_uc() {
        let envelope = CookieEnvelope::new(options("uc"));
        let legacy = encode_slots(&[
            ("portal".to_string(), "legacy-session".to_string()),
            ("auth".to_string(), "auth-session".to_string()),
        ]);
        let header = format!("{SESSION_COOKIE_NAME}={legacy}");
        assert_eq!(
            envelope.slots(&header, "new-uc"),
            vec![
                ("auth".to_string(), "auth-session".to_string()),
                ("uc".to_string(), "new-uc".to_string()),
            ]
        );
        assert_eq!(
            envelope.slots(&header, ""),
            vec![("auth".to_string(), "auth-session".to_string())]
        );
        let only_legacy = encode_slots(&[("portal".to_string(), "legacy-session".to_string())]);
        let header = format!("{SESSION_COOKIE_NAME}={only_legacy}");
        assert!(envelope.slots(&header, "").is_empty());
    }

    #[test]
    fn single_bare_cookie_value_is_treated_as_the_current_slot() {
        let envelope = CookieEnvelope::new(options("auth"));
        let header = format!("{SESSION_COOKIE_NAME}=bare-session");
        assert_eq!(envelope.parse("bare-session"), None);
        assert_eq!(
            envelope.slots(&header, "new-session"),
            vec![("auth".to_string(), "new-session".to_string())]
        );
    }

    #[test]
    fn header_preserves_cookie_attributes() {
        let envelope = CookieEnvelope::new(CookieEnvelopeOptions {
            cookie_slot: "uc".to_string(),
            cookie_secure: true,
            cookie_domain: Some(".example.com".to_string()),
            cookie_same_site: "lax".to_string(),
        });
        let cookie = envelope.header("", "session-1");
        assert!(cookie.contains("; Path=/"));
        assert!(cookie.contains("; Domain=.example.com"));
        assert!(cookie.contains("; HttpOnly; SameSite=lax"));
        assert!(cookie.contains("; Secure"));
    }

    #[test]
    fn secure_prefixed_cookie_is_always_secure_even_when_configuration_disables_it() {
        let envelope = CookieEnvelope::new(CookieEnvelopeOptions {
            cookie_slot: "uc".to_string(),
            cookie_secure: false,
            ..CookieEnvelopeOptions::default()
        });
        let cookie = envelope.header("", "session-1");
        assert!(cookie.contains("; Secure"));
    }

    struct TestRequest {
        cookie: Option<String>,
    }

    impl BdRequest for TestRequest {
        fn get_header(&self, _name: &str) -> Option<String> {
            None
        }

        fn get_cookie(&self, name: &str) -> Option<String> {
            (name == SESSION_COOKIE_NAME)
                .then(|| self.cookie.clone())
                .flatten()
        }

        fn get_param(&self, _name: &str) -> Option<String> {
            None
        }

        fn get_path(&self) -> String {
            "/".to_string()
        }

        fn get_method(&self) -> String {
            "GET".to_string()
        }
    }

    #[derive(Default)]
    struct TestResponse {
        headers: Vec<(String, String)>,
    }

    impl BdResponse for TestResponse {
        fn set_header(&mut self, name: &str, value: &str) {
            self.headers.push((name.to_string(), value.to_string()));
        }

        fn set_cookie(
            &mut self,
            _name: &str,
            _value: &str,
            _options: bd_token_adapter::context::CookieOptions,
        ) {
        }

        fn set_status(&mut self, _status: u16) {}

        fn set_json_body<T: serde::Serialize>(
            &mut self,
            _body: T,
        ) -> Result<(), serde_json::Error> {
            Ok(())
        }

        fn append_header(&mut self, name: &str, value: &str) {
            self.headers.push((name.to_string(), value.to_string()));
        }
    }

    #[test]
    fn adapters_read_and_write_through_bd_token_request_response() {
        let envelope = CookieEnvelope::new(options("uc"));
        let existing = encode_slots(&[
            ("auth".to_string(), "auth-session".to_string()),
            ("uc".to_string(), "old-uc-session".to_string()),
        ]);
        let header = format!("{SESSION_COOKIE_NAME}={existing}");
        let request = TestRequest {
            cookie: Some(existing.clone()),
        };
        assert_eq!(
            envelope.read_request(&request).as_deref(),
            Some("old-uc-session")
        );
        let mut response = TestResponse::default();
        envelope.write_response(&mut response, &header, "new-uc-session");
        assert_eq!(response.headers.len(), 1);
        let (name, cookie) = &response.headers[0];
        assert_eq!(name, "Set-Cookie");
        let value = cookie.split(';').next().unwrap().split_once('=').unwrap().1;
        assert_eq!(
            decode_slots(value).unwrap().last().unwrap().1,
            "new-uc-session"
        );
    }
}
