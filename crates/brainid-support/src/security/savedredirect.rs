use std::collections::HashSet;

use serde::{Deserialize, Deserializer, Serialize};

pub const BRAINID_SECURITY_SAVED_REDIRECT: &str = "BRAINID_SECURITY_SAVED_REDIRECT";

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum RedirectType {
    Parameter,
    Request,
}

fn is_not_blank(value: &str) -> bool {
    value.chars().any(|character| !character.is_whitespace())
}

fn default_method() -> String {
    "GET".to_string()
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct SavedRedirect {
    pub action: Option<String>,
    pub raw_query: Option<String>,
    pub method: String,
    pub parameters: Vec<Parameter>,
}

impl Default for SavedRedirect {
    fn default() -> Self {
        Self {
            action: None,
            raw_query: None,
            method: default_method(),
            parameters: Vec::new(),
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Parameter {
    pub key: String,
    #[serde(default, deserialize_with = "deserialize_value")]
    pub value: String,
}

fn deserialize_value<'de, D: Deserializer<'de>>(deserializer: D) -> Result<String, D::Error> {
    Ok(Option::<String>::deserialize(deserializer)?.unwrap_or_default())
}

impl Parameter {
    pub fn new(key: impl Into<String>, value: impl Into<String>) -> Self {
        Self {
            key: key.into(),
            value: value.into(),
        }
    }
}

pub fn from_request(
    method: &str,
    request_uri: &str,
    raw_query: Option<&str>,
    parameters: &[(String, Vec<String>)],
) -> SavedRedirect {
    let parameters = parameters
        .iter()
        .filter_map(|(key, values)| {
            values
                .first()
                .filter(|value| is_not_blank(value))
                .map(|value| Parameter::new(key.clone(), value.clone()))
        })
        .collect();
    SavedRedirect {
        action: Some(request_uri.to_string()),
        raw_query: raw_query.map(str::to_string),
        method: method.to_string(),
        parameters,
    }
}

pub fn from_redirect_uri(redirect_uri: &str) -> Result<Option<SavedRedirect>, url::ParseError> {
    if !is_not_blank(redirect_uri) {
        return Ok(None);
    }
    let mut url = url::Url::parse(redirect_uri)?;
    let pairs: Vec<(String, String)> = url
        .query_pairs()
        .map(|(key, value)| (key.into_owned(), value.into_owned()))
        .collect();
    url.set_query(None);
    let mut seen = HashSet::new();
    let mut parameters = Vec::new();
    for (key, value) in pairs {
        if seen.insert(key.clone()) && is_not_blank(&value) {
            parameters.push(Parameter::new(key, value));
        }
    }
    Ok(Some(SavedRedirect {
        action: Some(url.to_string()),
        raw_query: None,
        method: default_method(),
        parameters,
    }))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn saves_raw_query_for_request_redirect() {
        let redirect = from_request("GET", "/apps", Some("state=a%2Fb&next=c+d"), &[]);
        assert_eq!(redirect.raw_query.as_deref(), Some("state=a%2Fb&next=c+d"));
        assert_eq!(redirect.action.as_deref(), Some("/apps"));
        assert_eq!(redirect.method, "GET");
    }

    #[test]
    fn saves_request_redirect_details() {
        let parameters = vec![
            ("page".to_string(), vec!["2".to_string()]),
            ("blank".to_string(), vec!["   ".to_string()]),
            ("empty".to_string(), Vec::new()),
        ];
        let redirect = from_request("POST", "/apps", None, &parameters);
        assert_eq!(redirect.action.as_deref(), Some("/apps"));
        assert_eq!(redirect.method, "POST");
        assert_eq!(redirect.parameters, vec![Parameter::new("page", "2")]);
        assert!(redirect.raw_query.is_none());
    }

    #[test]
    fn saves_parameter_redirect() {
        let redirect = from_redirect_uri("https://client.example.com/callback?state=abc")
            .unwrap()
            .unwrap();
        assert_eq!(
            redirect.action.as_deref(),
            Some("https://client.example.com/callback")
        );
        assert_eq!(redirect.method, "GET");
        assert_eq!(redirect.parameters, vec![Parameter::new("state", "abc")]);
        assert!(redirect.raw_query.is_none());
    }

    #[test]
    fn skips_blank_redirect_uri_and_keeps_first_parameter_value() {
        assert!(from_redirect_uri("  ").unwrap().is_none());
        let redirect =
            from_redirect_uri("https://client.example.com/callback?state=first&state=second&x=%20")
                .unwrap()
                .unwrap();
        assert_eq!(redirect.parameters, vec![Parameter::new("state", "first")]);
    }

    #[test]
    fn serializes_saved_redirect_with_camel_case_fields() {
        let redirect = from_request("GET", "/apps", Some("a=b"), &[]);
        let value = serde_json::to_value(redirect).unwrap();
        assert_eq!(value["rawQuery"], "a=b");
        assert!(value["action"].is_string());
    }

    #[test]
    fn serializes_plain_parameter_array_without_type_markers() {
        let parameters = vec![
            ("SAMLRequest".to_string(), vec!["abc+def".to_string()]),
            ("blank".to_string(), vec![" ".to_string()]),
        ];
        let redirect = from_request("POST", "/authorize/saml/app/sso", None, &parameters);
        let value = serde_json::to_value(&redirect).unwrap();
        assert_eq!(value["method"], "POST");
        assert_eq!(value["parameters"][0]["key"], "SAMLRequest");
        assert_eq!(value["parameters"][0]["value"], "abc+def");
        assert_eq!(value["parameters"].as_array().unwrap().len(), 1);
        assert!(value["rawQuery"].is_null());
        let parsed: SavedRedirect = serde_json::from_value(value).unwrap();
        assert_eq!(parsed, redirect);
    }

    #[test]
    fn deserializes_the_plain_rust_saved_redirect_shape() {
        let value = serde_json::json!({
            "action": "/apps",
            "rawQuery": "a=b",
            "method": "GET",
            "parameters": [{"key": "a", "value": "b"}, {"key": "empty", "value": null}]
        });
        let redirect: SavedRedirect = serde_json::from_value(value).unwrap();
        assert_eq!(redirect.action.as_deref(), Some("/apps"));
        assert_eq!(redirect.method, "GET");
        assert_eq!(
            redirect.parameters,
            vec![Parameter::new("a", "b"), Parameter::new("empty", "")]
        );
    }

    #[test]
    fn defaults_missing_saved_redirect_fields() {
        let redirect: SavedRedirect = serde_json::from_value(serde_json::json!({})).unwrap();
        assert_eq!(redirect, SavedRedirect::default());
    }
}
