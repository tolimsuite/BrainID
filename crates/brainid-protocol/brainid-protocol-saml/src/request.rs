use std::collections::BTreeMap;

use url::form_urlencoded;

fn parse_form(value: &str) -> BTreeMap<String, Vec<String>> {
    let mut parameters: BTreeMap<String, Vec<String>> = BTreeMap::new();
    for (key, item) in form_urlencoded::parse(value.as_bytes()) {
        parameters
            .entry(key.into_owned())
            .or_default()
            .push(item.into_owned());
    }
    parameters
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct SamlHttpRequest {
    method: String,
    query_string: Option<String>,
    parameters: BTreeMap<String, Vec<String>>,
}

impl SamlHttpRequest {
    pub fn redirect(query_string: &str) -> Self {
        Self {
            method: "GET".to_string(),
            query_string: Some(query_string.to_string()),
            parameters: parse_form(query_string),
        }
    }

    pub fn post(body: &str) -> Self {
        Self {
            method: "POST".to_string(),
            query_string: None,
            parameters: parse_form(body),
        }
    }

    pub fn from_parts(
        method: &str,
        query_string: Option<&str>,
        parameters: BTreeMap<String, Vec<String>>,
    ) -> Self {
        Self {
            method: method.to_string(),
            query_string: query_string.map(str::to_string),
            parameters,
        }
    }

    pub fn method(&self) -> &str {
        &self.method
    }

    pub fn query_string(&self) -> Option<&str> {
        self.query_string.as_deref()
    }

    pub fn parameter(&self, name: &str) -> Option<&str> {
        self.parameters
            .get(name)
            .and_then(|values| values.first())
            .map(String::as_str)
    }

    pub fn parameter_values(&self, name: &str) -> &[String] {
        self.parameters.get(name).map(Vec::as_slice).unwrap_or(&[])
    }
}
