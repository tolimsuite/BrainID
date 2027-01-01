use std::collections::BTreeMap;
use std::env;
use std::fs;
use std::path::Path;
use std::sync::OnceLock;

use serde::Deserialize;

const DEFAULT_CONFIG_FILE: &str = "config/default.toml";
const CONFIG_FILE_ENV: &str = "BRAINID_CONFIG_FILE";
const FILE_SUFFIX: &str = "_FILE";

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

/// Resolves a setting from an explicit environment variable, a `{NAME}_FILE` secret file, or
/// the `config/default.toml` defaults, in that order. A non-empty explicit variable always
/// wins; when it is unset or empty, a non-empty `{NAME}_FILE` path is read and trimmed. An
/// unreadable secret file panics with a clear message so misconfigured deployments fail fast.
pub fn var(name: &str) -> Result<String, env::VarError> {
    match lookup(name) {
        Ok(Some(value)) => Ok(value),
        Ok(None) => Err(env::VarError::NotPresent),
        Err(message) => panic!("{message}"),
    }
}

/// Non-panicking variant of [`var`] that returns the concrete file-system error message for
/// an unreadable `{NAME}_FILE` secret instead of panicking.
pub fn lookup(name: &str) -> Result<Option<String>, String> {
    resolve(
        name,
        |key| env::var(key).ok(),
        |path| fs::read_to_string(path),
        DEFAULTS.get(),
    )
}

fn resolve(
    name: &str,
    env_lookup: impl Fn(&str) -> Option<String>,
    mut read_file: impl FnMut(&str) -> std::io::Result<String>,
    defaults: Option<&BTreeMap<String, String>>,
) -> Result<Option<String>, String> {
    let explicit = env_lookup(name);
    if let Some(value) = explicit.as_deref().filter(|value| !value.is_empty()) {
        return Ok(Some(value.to_string()));
    }
    if !name.ends_with(FILE_SUFFIX) {
        let file_var = format!("{name}{FILE_SUFFIX}");
        if let Some(path) = env_lookup(&file_var).filter(|path| !path.trim().is_empty()) {
            let path = path.trim();
            let text = read_file(path)
                .map_err(|error| format!("cannot read secret file {file_var}={path}: {error}"))?;
            return Ok(Some(text.trim().to_string()));
        }
    }
    if explicit.is_some() {
        return Ok(explicit);
    }
    Ok(defaults.and_then(|defaults| defaults.get(name)).cloned())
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

    fn env_map<'a>(entries: &'a [(&'a str, &'a str)]) -> impl Fn(&str) -> Option<String> + 'a {
        move |key| {
            entries
                .iter()
                .find(|(name, _)| *name == key)
                .map(|(_, value)| (*value).to_string())
        }
    }

    #[test]
    fn explicit_environment_value_wins_over_secret_file() {
        let value = resolve(
            "BRAINID_DATASOURCE_PASSWORD",
            env_map(&[
                ("BRAINID_DATASOURCE_PASSWORD", "explicit-secret"),
                (
                    "BRAINID_DATASOURCE_PASSWORD_FILE",
                    "/run/secrets/datasource_password",
                ),
            ]),
            |_| Ok("file-secret\n".to_string()),
            None,
        )
        .unwrap();
        assert_eq!(value.as_deref(), Some("explicit-secret"));
    }

    #[test]
    fn secret_file_is_read_and_trimmed_when_environment_value_is_absent() {
        let mut read_path = None;
        let value = resolve(
            "BRAINID_DATASOURCE_PASSWORD",
            env_map(&[(
                "BRAINID_DATASOURCE_PASSWORD_FILE",
                "/run/secrets/datasource_password",
            )]),
            |path| {
                read_path = Some(path.to_string());
                Ok("  file-secret\r\n\n".to_string())
            },
            None,
        )
        .unwrap();
        assert_eq!(
            read_path.as_deref(),
            Some("/run/secrets/datasource_password")
        );
        assert_eq!(value.as_deref(), Some("file-secret"));
    }

    #[test]
    fn empty_environment_value_falls_back_to_secret_file() {
        let value = resolve(
            "BRAINID_REDIS_PASSWORD",
            env_map(&[
                ("BRAINID_REDIS_PASSWORD", ""),
                ("BRAINID_REDIS_PASSWORD_FILE", "/run/secrets/redis_password"),
            ]),
            |_| Ok("redis-secret".to_string()),
            None,
        )
        .unwrap();
        assert_eq!(value.as_deref(), Some("redis-secret"));
    }

    #[test]
    fn unreadable_secret_file_reports_the_variable_path_and_reason() {
        let error = resolve(
            "BRAINID_RABBITMQ_PASSWORD",
            env_map(&[(
                "BRAINID_RABBITMQ_PASSWORD_FILE",
                "/run/secrets/missing_password",
            )]),
            |path| {
                assert_eq!(path, "/run/secrets/missing_password");
                Err(std::io::Error::new(
                    std::io::ErrorKind::NotFound,
                    "No such file or directory",
                ))
            },
            None,
        )
        .unwrap_err();
        assert!(error.contains("cannot read secret file BRAINID_RABBITMQ_PASSWORD_FILE=/run/secrets/missing_password"), "{error}");
        assert!(error.contains("No such file or directory"), "{error}");
    }

    #[test]
    fn empty_secret_file_variable_is_ignored_and_defaults_apply() {
        let defaults =
            BTreeMap::from([("BRAINID_REDIS_HOST".to_string(), "localhost".to_string())]);
        let value = resolve(
            "BRAINID_REDIS_HOST",
            env_map(&[("BRAINID_REDIS_HOST_FILE", "   ")]),
            |_| panic!("empty file path must not be read"),
            Some(&defaults),
        )
        .unwrap();
        assert_eq!(value.as_deref(), Some("localhost"));
    }

    #[test]
    fn explicit_empty_environment_value_overrides_defaults() {
        let defaults =
            BTreeMap::from([("BRAINID_REDIS_PASSWORD".to_string(), "default".to_string())]);
        let value = resolve(
            "BRAINID_REDIS_PASSWORD",
            env_map(&[("BRAINID_REDIS_PASSWORD", "")]),
            |_| panic!("empty environment value must not trigger file reads"),
            Some(&defaults),
        )
        .unwrap();
        assert_eq!(value.as_deref(), Some(""));
    }

    #[test]
    fn file_suffixed_names_are_not_resolved_recursively() {
        let value = resolve(
            "BRAINID_DATASOURCE_PASSWORD_FILE",
            env_map(&[("BRAINID_DATASOURCE_PASSWORD_FILE", "/run/secrets/password")]),
            |_| panic!("file-suffixed names must not append another suffix"),
            None,
        )
        .unwrap();
        assert_eq!(value.as_deref(), Some("/run/secrets/password"));
    }

    #[test]
    fn missing_setting_maps_to_not_present() {
        let missing = resolve(
            "BRAINID_ABSENT_SETTING",
            env_map(&[]),
            |_| Ok(String::new()),
            None,
        )
        .unwrap();
        assert_eq!(missing, None);
    }
}
