use std::collections::HashSet;

use serde::ser::{SerializeMap, SerializeTuple};
use serde::{Deserialize, Serialize, Serializer};

pub const BRAINID_SECURITY_SAVED_REDIRECT: &str = "BRAINID_SECURITY_SAVED_REDIRECT";
const SAVED_REDIRECT_CLASS: &str = "cn.tolim.brainid.support.security.savedredirect.SavedRedirect";
const PARAMETER_CLASS: &str =
    "cn.tolim.brainid.support.security.savedredirect.SavedRedirect$Parameter";
const ARRAY_LIST_CLASS: &str = "java.util.ArrayList";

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

#[derive(Debug, Clone, PartialEq, Eq)]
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

#[derive(Debug, Clone, PartialEq, Eq, Deserialize)]
pub struct Parameter {
    pub key: String,
    #[serde(default)]
    pub value: String,
}

struct JavaParameterList<'a>(&'a [Parameter]);

impl Serialize for JavaParameterList<'_> {
    fn serialize<S: Serializer>(&self, serializer: S) -> Result<S::Ok, S::Error> {
        let mut tuple = serializer.serialize_tuple(2)?;
        tuple.serialize_element(ARRAY_LIST_CLASS)?;
        tuple.serialize_element(self.0)?;
        tuple.end()
    }
}

impl Serialize for Parameter {
    fn serialize<S: Serializer>(&self, serializer: S) -> Result<S::Ok, S::Error> {
        let mut map = serializer.serialize_map(Some(3))?;
        map.serialize_entry("@class", PARAMETER_CLASS)?;
        map.serialize_entry("key", &self.key)?;
        map.serialize_entry("value", &self.value)?;
        map.end()
    }
}

impl Serialize for SavedRedirect {
    fn serialize<S: Serializer>(&self, serializer: S) -> Result<S::Ok, S::Error> {
        let mut map = serializer.serialize_map(Some(5))?;
        map.serialize_entry("@class", SAVED_REDIRECT_CLASS)?;
        map.serialize_entry("action", &self.action)?;
        map.serialize_entry("method", &self.method)?;
        map.serialize_entry("parameters", &JavaParameterList(&self.parameters))?;
        map.serialize_entry("rawQuery", &self.raw_query)?;
        map.end()
    }
}

impl<'de> Deserialize<'de> for SavedRedirect {
    fn deserialize<D: serde::Deserializer<'de>>(deserializer: D) -> Result<Self, D::Error> {
        use serde::de::Error;
        let value = serde_json::Value::deserialize(deserializer)?;
        let object = value
            .as_object()
            .ok_or_else(|| D::Error::custom("saved redirect must be a JSON object"))?;
        let action = text_field(object.get("action"))
            .map_err(D::Error::custom)?
            .map(str::to_string);
        let raw_query = text_field(object.get("rawQuery"))
            .map_err(D::Error::custom)?
            .map(str::to_string);
        let method = text_field(object.get("method"))
            .map_err(D::Error::custom)?
            .filter(|value| !value.is_empty())
            .map(str::to_string)
            .unwrap_or_else(default_method);
        let parameters = match object.get("parameters") {
            None | Some(serde_json::Value::Null) => Vec::new(),
            Some(value) => parse_parameters(value).map_err(D::Error::custom)?,
        };
        Ok(Self {
            action,
            raw_query,
            method,
            parameters,
        })
    }
}

fn text_field(value: Option<&serde_json::Value>) -> Result<Option<&str>, String> {
    match value {
        None | Some(serde_json::Value::Null) => Ok(None),
        Some(serde_json::Value::String(text)) => Ok(Some(text.as_str())),
        Some(_) => Err("saved redirect field must be a string".to_string()),
    }
}

fn parse_parameters(value: &serde_json::Value) -> Result<Vec<Parameter>, String> {
    let items = match value {
        serde_json::Value::Array(items)
            if items.len() == 2 && items[0].is_string() && items[1].is_array() =>
        {
            items[1]
                .as_array()
                .ok_or_else(|| "saved redirect parameters must be an array".to_string())?
        }
        serde_json::Value::Array(items) => items.as_slice(),
        _ => return Err("saved redirect parameters must be an array".to_string()),
    };
    items
        .iter()
        .map(|item| {
            let object = item
                .as_object()
                .ok_or_else(|| "saved redirect parameter must be an object".to_string())?;
            let key = text_field(object.get("key"))?
                .ok_or_else(|| "saved redirect parameter key is required".to_string())?
                .to_string();
            let value = text_field(object.get("value"))?
                .unwrap_or_default()
                .to_string();
            Ok(Parameter { key, value })
        })
        .collect()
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
    fn serializes_the_spring_session_java_type_layout() {
        let parameters = vec![
            ("SAMLRequest".to_string(), vec!["abc+def".to_string()]),
            ("blank".to_string(), vec![" ".to_string()]),
        ];
        let redirect = from_request("POST", "/authorize/saml/app/sso", None, &parameters);
        let value = serde_json::to_value(&redirect).unwrap();
        assert_eq!(
            value["@class"],
            "cn.tolim.brainid.support.security.savedredirect.SavedRedirect"
        );
        assert_eq!(value["method"], "POST");
        assert_eq!(value["parameters"][0], "java.util.ArrayList");
        assert_eq!(value["parameters"][1][0]["@class"], PARAMETER_CLASS);
        assert_eq!(value["parameters"][1][0]["key"], "SAMLRequest");
        assert_eq!(value["parameters"][1][0]["value"], "abc+def");
        assert_eq!(value["parameters"][1].as_array().unwrap().len(), 1);
        assert!(value["rawQuery"].is_null());
        let parsed: SavedRedirect = serde_json::from_value(value).unwrap();
        assert_eq!(parsed, redirect);
    }

    #[test]
    fn deserializes_a_java_serialized_saved_redirect() {
        let value = serde_json::json!({
            "@class": "cn.tolim.brainid.support.security.savedredirect.SavedRedirect",
            "action": "/apis/brainid.tolim.cn/v1/authorize/saml/app/sso",
            "method": "POST",
            "parameters": ["java.util.ArrayList", [
                {
                    "@class": "cn.tolim.brainid.support.security.savedredirect.SavedRedirect$Parameter",
                    "key": "SAMLRequest",
                    "value": "abc+def"
                }
            ]],
            "rawQuery": "SAMLRequest=abc%2Bdef&RelayState=r"
        });
        let redirect: SavedRedirect = serde_json::from_value(value).unwrap();
        assert_eq!(
            redirect.action.as_deref(),
            Some("/apis/brainid.tolim.cn/v1/authorize/saml/app/sso")
        );
        assert_eq!(redirect.method, "POST");
        assert_eq!(
            redirect.raw_query.as_deref(),
            Some("SAMLRequest=abc%2Bdef&RelayState=r")
        );
        assert_eq!(
            redirect.parameters,
            vec![Parameter::new("SAMLRequest", "abc+def")]
        );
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
