use std::collections::BTreeMap;
use std::env;
use std::fs;
use std::path::Path;
use std::sync::OnceLock;

use serde::Deserialize;

const DEFAULT_CONFIG_FILE: &str = "config/default.toml";
const CONFIG_FILE_ENV: &str = "BRAINID_CONFIG_FILE";

static DEFAULTS: OnceLock<BTreeMap<String, String>> = OnceLock::new();

#[derive(Debug, Default, Deserialize)]
struct ConfigDocument {
    #[serde(default)]
    env: BTreeMap<String, toml::Value>,
}

pub fn init() -> Result<(), String> {
    let path = env::var(CONFIG_FILE_ENV)
        .ok()
        .filter(|value| !value.trim().is_empty())
        .unwrap_or_else(|| DEFAULT_CONFIG_FILE.to_string());
    let defaults = load_file(Path::new(&path))?;
    let _ = DEFAULTS.set(defaults);
    Ok(())
}

pub fn var(name: &str) -> Result<String, env::VarError> {
    match env::var(name) {
        Ok(value) => Ok(value),
        Err(error) => DEFAULTS
            .get()
            .and_then(|defaults| defaults.get(name))
            .cloned()
            .ok_or(error),
    }
}

fn load_file(path: &Path) -> Result<BTreeMap<String, String>, String> {
    let text = match fs::read_to_string(path) {
        Ok(text) => text,
        Err(error) if error.kind() == std::io::ErrorKind::NotFound => return Ok(BTreeMap::new()),
        Err(error) => return Err(format!("cannot read {}: {error}", path.display())),
    };
    parse_document(&text).map_err(|error| format!("invalid {}: {error}", path.display()))
}

fn parse_document(text: &str) -> Result<BTreeMap<String, String>, String> {
    let document: ConfigDocument = toml::from_str(text).map_err(|error| error.to_string())?;
    document
        .env
        .into_iter()
        .map(|(name, value)| {
            let value = match value {
                toml::Value::String(value) => value,
                toml::Value::Integer(value) => value.to_string(),
                toml::Value::Float(value) => value.to_string(),
                toml::Value::Boolean(value) => value.to_string(),
                toml::Value::Datetime(value) => value.to_string(),
                _ => return Err(format!("{name} must be a scalar value")),
            };
            Ok((name.to_ascii_uppercase(), value))
        })
        .collect()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_scalar_env_defaults_and_normalizes_names() {
        let defaults = parse_document(
            "[env]\nBRAINID_FLAG = true\nBRAINID_PORT = 9200\nBRAINID_NAME = \"brainid\"\n",
        )
        .unwrap();
        assert_eq!(
            defaults.get("BRAINID_FLAG").map(String::as_str),
            Some("true")
        );
        assert_eq!(
            defaults.get("BRAINID_PORT").map(String::as_str),
            Some("9200")
        );
        assert_eq!(
            defaults.get("BRAINID_NAME").map(String::as_str),
            Some("brainid")
        );
    }

    #[test]
    fn repository_default_config_defines_core_defaults() {
        let defaults = parse_document(include_str!("../../../config/default.toml")).unwrap();
        assert_eq!(
            defaults.get("BRAINID_DATASOURCE_URL").map(String::as_str),
            Some("jdbc:postgresql://localhost:5432/brainid")
        );
        assert_eq!(
            defaults
                .get("BRAINID_SERVER_AUTHPUBLICBASEURL")
                .map(String::as_str),
            Some("http://localhost:1990")
        );
    }
}
