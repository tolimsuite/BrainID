use axum::body::Body;
use axum::http::{StatusCode, header};
use axum::response::Response;
use base64::Engine as _;
use brainid_support::constant::V1_API_PATH;
use brainid_support::i18n::Messages;
use brainid_support::result::ApiRestResult;
use serde::{Deserialize, Serialize};
use sqlx::PgPool;
use uuid::Uuid;

use crate::error::CoreError;
use crate::message::rabbitmq::RabbitMqPublisherFactory;
use crate::system_ui_config::{SYSTEM_UI_KEYS, SystemUiConfig, resolve_system_ui_config};

pub const SYSTEM_NAME_KEY: &str = "system.config.name";
pub const SYSTEM_ICON_META_KEY: &str = "system.config.icon_meta";
pub const SYSTEM_ICON_DATA_KEY: &str = "system.config.icon_data";
pub const SYSTEM_CONFIG_BEAN_NAME: &str = "systemConfig";
pub const DEFAULT_SYSTEM_NAME: &str = "BrainID";
pub const DEFAULT_SYSTEM_ICON_URL: &str = "/ui-assets/BrainID.svg";
pub const SYSTEM_NAME_MAX_LENGTH: usize = 50;
pub const SYSTEM_ICON_MAX_BYTES: usize = 2 * 1024 * 1024;
pub const SYSTEM_CONFIG_BODY_LIMIT: usize = 4 * 1024 * 1024;

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct SystemConfigResult {
    pub name: String,
    pub icon_url: String,
    pub default_name: String,
    pub default_icon_url: String,
    pub using_default_icon: bool,
    pub login_subtitle: String,
    pub login_background: String,
    pub primary_color: String,
    pub footer_text: String,
    pub copyright: String,
    pub theme_mode: String,
    pub show_footer: bool,
}

impl SystemConfigResult {
    pub fn ui_config(&self) -> SystemUiConfig {
        SystemUiConfig {
            login_subtitle: self.login_subtitle.clone(),
            login_background: self.login_background.clone(),
            primary_color: self.primary_color.clone(),
            footer_text: self.footer_text.clone(),
            copyright: self.copyright.clone(),
            theme_mode: self.theme_mode.clone(),
            show_footer: self.show_footer,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
pub struct SystemIconMeta {
    pub content_type: String,
    pub size: usize,
    pub version: String,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct SystemIcon {
    pub content_type: String,
    pub bytes: Vec<u8>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct PreparedSystemIcon {
    pub meta: SystemIconMeta,
    pub encoded: String,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum SystemNameError {
    Required,
    TooLong,
    Invalid,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum SystemIconError {
    Empty,
    TooLarge,
    Unsupported,
}

pub fn normalize_system_name(value: &str) -> Result<String, SystemNameError> {
    let trimmed = value.trim();
    if trimmed.is_empty() {
        return Err(SystemNameError::Required);
    }
    if trimmed.chars().count() > SYSTEM_NAME_MAX_LENGTH {
        return Err(SystemNameError::TooLong);
    }
    if trimmed
        .chars()
        .any(|character| character == '<' || character == '>' || character.is_control())
    {
        return Err(SystemNameError::Invalid);
    }
    Ok(trimmed.to_string())
}

const ALLOWED_SVG_ELEMENTS: &[&str] = &[
    "svg",
    "g",
    "defs",
    "title",
    "desc",
    "path",
    "circle",
    "ellipse",
    "rect",
    "line",
    "polyline",
    "polygon",
    "text",
    "tspan",
    "use",
    "symbol",
    "linearGradient",
    "radialGradient",
    "stop",
    "clipPath",
    "mask",
    "pattern",
    "filter",
    "feBlend",
    "feColorMatrix",
    "feComponentTransfer",
    "feComposite",
    "feDropShadow",
    "feFlood",
    "feFuncA",
    "feFuncB",
    "feFuncG",
    "feFuncR",
    "feGaussianBlur",
    "feMerge",
    "feMergeNode",
    "feMorphology",
    "feOffset",
    "feTile",
    "feTurbulence",
];

fn is_safe_svg(data: &[u8]) -> bool {
    let Ok(text) = std::str::from_utf8(data) else {
        return false;
    };
    let text = text.trim_start_matches('\u{feff}').trim_start();
    let lower = text.to_ascii_lowercase();
    if !(lower.starts_with("<svg") || lower.starts_with("<?xml")) {
        return false;
    }
    if lower.contains("<!doctype")
        || lower.contains("<!entity")
        || lower.contains("<?xml-stylesheet")
        || lower.contains("<script")
    {
        return false;
    }
    let Ok(document) = roxmltree::Document::parse(text) else {
        return false;
    };
    let root = document.root_element();
    let root_name = root.tag_name();
    if root_name.name() != "svg" {
        return false;
    }
    let svg_namespace = Some("http://www.w3.org/2000/svg");
    if !root_name.namespace().is_none() && root_name.namespace() != svg_namespace {
        return false;
    }
    for node in document.descendants().filter(|node| node.is_element()) {
        let tag = node.tag_name();
        if !ALLOWED_SVG_ELEMENTS.contains(&tag.name()) {
            return false;
        }
        if !tag.namespace().is_none() && tag.namespace() != svg_namespace {
            return false;
        }
        for attribute in node.attributes() {
            let name = attribute.name().to_ascii_lowercase();
            let value = attribute.value().to_ascii_lowercase();
            if name.starts_with("on") {
                return false;
            }
            if value.contains("javascript:")
                || value.contains("vbscript:")
                || value.contains("data:text/html")
                || value.contains("data:image/svg")
                || value.contains("expression(")
                || value.contains("@import")
                || value.contains("-moz-binding")
                || value.contains("behavior:")
            {
                return false;
            }
            if (name == "href" || name == "src") && !attribute.value().trim_start().starts_with('#')
            {
                return false;
            }
            if value.contains("url(") {
                let mut rest = value.as_str();
                while let Some(position) = rest.find("url(") {
                    let after = rest[position + 4..].trim_start();
                    if !after.starts_with('#') {
                        return false;
                    }
                    rest = after;
                }
            }
        }
    }
    true
}

pub fn prepare_system_icon(data: &[u8]) -> Result<PreparedSystemIcon, SystemIconError> {
    if data.is_empty() {
        return Err(SystemIconError::Empty);
    }
    if data.len() > SYSTEM_ICON_MAX_BYTES {
        return Err(SystemIconError::TooLarge);
    }
    let content_type = if data.starts_with(&[0x89, b'P', b'N', b'G', 0x0d, 0x0a, 0x1a, 0x0a]) {
        "image/png"
    } else if data.starts_with(&[0xff, 0xd8, 0xff]) {
        "image/jpeg"
    } else if data.starts_with(&[0x00, 0x00, 0x01, 0x00]) {
        "image/x-icon"
    } else if is_safe_svg(data) {
        "image/svg+xml"
    } else {
        return Err(SystemIconError::Unsupported);
    };
    let meta = SystemIconMeta {
        content_type: content_type.to_string(),
        size: data.len(),
        version: Uuid::new_v4().to_string(),
    };
    let encoded = base64::engine::general_purpose::STANDARD.encode(data);
    Ok(PreparedSystemIcon { meta, encoded })
}

fn system_icon_url(version: &str) -> String {
    format!("{V1_API_PATH}/system/icon?v={version}")
}

pub fn build_system_config(name: Option<&str>, icon_meta: Option<&str>) -> SystemConfigResult {
    build_system_config_with_ui(name, icon_meta, SystemUiConfig::default())
}

pub fn build_system_config_with_ui(
    name: Option<&str>,
    icon_meta: Option<&str>,
    ui: SystemUiConfig,
) -> SystemConfigResult {
    let name = name
        .and_then(|value| normalize_system_name(value).ok())
        .unwrap_or_else(|| DEFAULT_SYSTEM_NAME.to_string());
    let meta = icon_meta
        .and_then(|value| serde_json::from_str::<SystemIconMeta>(value).ok())
        .filter(|meta| !meta.version.trim().is_empty() && !meta.content_type.trim().is_empty());
    let (icon_url, using_default_icon) = match meta {
        Some(meta) => (system_icon_url(&meta.version), false),
        None => (DEFAULT_SYSTEM_ICON_URL.to_string(), true),
    };
    SystemConfigResult {
        name,
        icon_url,
        default_name: DEFAULT_SYSTEM_NAME.to_string(),
        default_icon_url: DEFAULT_SYSTEM_ICON_URL.to_string(),
        using_default_icon,
        login_subtitle: ui.login_subtitle,
        login_background: ui.login_background,
        primary_color: ui.primary_color,
        footer_text: ui.footer_text,
        copyright: ui.copyright,
        theme_mode: ui.theme_mode,
        show_footer: ui.show_footer,
    }
}

async fn load_values(
    pool: &PgPool,
    names: &[&str],
) -> Result<Vec<(String, Option<String>)>, CoreError> {
    let names: Vec<String> = names.iter().map(|name| (*name).to_string()).collect();
    sqlx::query_as::<_, (String, Option<String>)>(
        "SELECT name_, value_ FROM brainid_setting WHERE name_ = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY update_time DESC NULLS LAST",
    )
    .bind(names)
    .fetch_all(pool)
    .await
    .map_err(CoreError::dependency)
}

fn first_value(rows: &[(String, Option<String>)], key: &str) -> Option<String> {
    rows.iter()
        .find(|(name, _)| name == key)
        .and_then(|(_, value)| value.clone())
}

pub async fn load_system_config(pool: &PgPool) -> Result<SystemConfigResult, CoreError> {
    let mut keys = vec![SYSTEM_NAME_KEY, SYSTEM_ICON_META_KEY];
    keys.extend_from_slice(SYSTEM_UI_KEYS);
    let rows = load_values(pool, &keys).await?;
    let name = first_value(&rows, SYSTEM_NAME_KEY);
    let icon_meta = first_value(&rows, SYSTEM_ICON_META_KEY);
    let ui = resolve_system_ui_config(|key| first_value(&rows, key));
    Ok(build_system_config_with_ui(
        name.as_deref(),
        icon_meta.as_deref(),
        ui,
    ))
}

pub fn invalidate_system_config_cache() {}

pub async fn load_system_config_cached(pool: &PgPool) -> Result<SystemConfigResult, CoreError> {
    load_system_config(pool).await
}

pub async fn load_system_icon(pool: &PgPool) -> Result<Option<SystemIcon>, CoreError> {
    let rows = load_values(pool, &[SYSTEM_ICON_META_KEY, SYSTEM_ICON_DATA_KEY]).await?;
    let Some(meta_value) = first_value(&rows, SYSTEM_ICON_META_KEY) else {
        return Ok(None);
    };
    let Some(data_value) = first_value(&rows, SYSTEM_ICON_DATA_KEY) else {
        return Ok(None);
    };
    let meta: SystemIconMeta = serde_json::from_str(&meta_value)
        .map_err(|error| CoreError::Message(format!("invalid system icon metadata: {error}")))?;
    let bytes = base64::engine::general_purpose::STANDARD
        .decode(data_value.trim())
        .map_err(|error| CoreError::Message(format!("invalid system icon data: {error}")))?;
    Ok(Some(SystemIcon {
        content_type: meta.content_type,
        bytes,
    }))
}

fn json_no_store_response(body: &impl Serialize) -> Response {
    let mut response = crate::web::json_response(body);
    response.headers_mut().insert(
        header::CACHE_CONTROL,
        header::HeaderValue::from_static("no-store"),
    );
    response
}

fn empty_status_response(status: StatusCode) -> Response {
    Response::builder()
        .status(status)
        .body(Body::empty())
        .unwrap_or_else(|_| Response::new(Body::empty()))
}

pub async fn public_config_response(pool: &PgPool) -> Response {
    match load_system_config_cached(pool).await {
        Ok(result) => json_no_store_response(&ApiRestResult::ok(result)),
        Err(error) => {
            tracing::error!(
                %error,
                "{}",
                Messages::get0("log.core.system_config.load_failed")
            );
            let mut response = crate::web::json_response(&ApiRestResult::<()>::err());
            *response.status_mut() = StatusCode::INTERNAL_SERVER_ERROR;
            response.headers_mut().insert(
                header::CACHE_CONTROL,
                header::HeaderValue::from_static("no-store"),
            );
            response
        }
    }
}

pub async fn public_icon_response(pool: &PgPool) -> Response {
    match load_system_icon(pool).await {
        Ok(Some(icon)) => Response::builder()
            .status(StatusCode::OK)
            .header(header::CONTENT_TYPE, icon.content_type)
            .header(header::CACHE_CONTROL, "public, max-age=31536000, immutable")
            .header("X-Content-Type-Options", "nosniff")
            .header("Content-Security-Policy", "default-src 'none'; sandbox")
            .body(Body::from(icon.bytes))
            .unwrap_or_else(|_| empty_status_response(StatusCode::INTERNAL_SERVER_ERROR)),
        Ok(None) => empty_status_response(StatusCode::NOT_FOUND),
        Err(error) => {
            tracing::error!(
                %error,
                "{}",
                Messages::get0("log.core.system_config.icon_load_failed")
            );
            empty_status_response(StatusCode::NOT_FOUND)
        }
    }
}

pub fn notify_system_config_changed(factory: Option<&RabbitMqPublisherFactory>) {
    invalidate_system_config_cache();
    if let Some(factory) = factory
        && let Err(error) =
            crate::message::rabbitmq::publish_config_refresh(factory, SYSTEM_CONFIG_BEAN_NAME)
    {
        tracing::warn!(
            %error,
            "{}",
            Messages::get0("log.core.system_config.refresh_publish_failed")
        );
    }
}

#[cfg(test)]
mod tests {
    use serde_json::json;

    use super::*;

    #[test]
    fn normalizes_valid_system_names() {
        assert_eq!(
            normalize_system_name("  Acme ID  "),
            Ok("Acme ID".to_string())
        );
        assert_eq!(
            normalize_system_name("大脑 ID 2026"),
            Ok("大脑 ID 2026".to_string())
        );
        assert_eq!(normalize_system_name("   "), Err(SystemNameError::Required));
        assert_eq!(
            normalize_system_name(&"a".repeat(SYSTEM_NAME_MAX_LENGTH + 1)),
            Err(SystemNameError::TooLong)
        );
        assert_eq!(
            normalize_system_name("<script>alert(1)</script>"),
            Err(SystemNameError::Invalid)
        );
        assert_eq!(
            normalize_system_name("line\nbreak"),
            Err(SystemNameError::Invalid)
        );
    }

    #[test]
    fn validates_supported_icon_formats_and_limits() {
        let png =
            prepare_system_icon(&[0x89, b'P', b'N', b'G', 0x0d, 0x0a, 0x1a, 0x0a, 1]).expect("png");
        assert_eq!(png.meta.content_type, "image/png");
        assert_eq!(png.meta.size, 9);
        assert!(!png.meta.version.is_empty());

        let jpeg = prepare_system_icon(&[0xff, 0xd8, 0xff, 0xe0]).expect("jpeg");
        assert_eq!(jpeg.meta.content_type, "image/jpeg");

        let ico = prepare_system_icon(&[0x00, 0x00, 0x01, 0x00]).expect("ico");
        assert_eq!(ico.meta.content_type, "image/x-icon");

        let svg = prepare_system_icon(
            br##"<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 16 16"><defs><linearGradient id="g"><stop offset="0" stop-color="#fff"/></linearGradient></defs><circle cx="8" cy="8" r="7" fill="url(#g)"/></svg>"##,
        )
        .expect("svg");
        assert_eq!(svg.meta.content_type, "image/svg+xml");

        assert_eq!(prepare_system_icon(&[]), Err(SystemIconError::Empty));
        assert_eq!(
            prepare_system_icon(b"<svg onload=\"alert(1)\"></svg>"),
            Err(SystemIconError::Unsupported)
        );
        assert_eq!(
            prepare_system_icon(
                br#"<svg xmlns="http://www.w3.org/2000/svg"><script>alert(1)</script></svg>"#
            ),
            Err(SystemIconError::Unsupported)
        );
        assert_eq!(
            prepare_system_icon(
                br#"<svg xmlns="http://www.w3.org/2000/svg"><use href="https://evil.example/x.svg#a"/></svg>"#
            ),
            Err(SystemIconError::Unsupported)
        );
        assert_eq!(
            prepare_system_icon(
                br#"<!DOCTYPE svg [<!ENTITY xxe SYSTEM "file:///etc/passwd">]><svg xmlns="http://www.w3.org/2000/svg">&xxe;</svg>"#
            ),
            Err(SystemIconError::Unsupported)
        );
        assert_eq!(
            prepare_system_icon(
                b"<svg xmlns=\"http://www.w3.org/2000/svg\"><foreignObject/></svg>"
            ),
            Err(SystemIconError::Unsupported)
        );
        assert_eq!(
            prepare_system_icon(&vec![0x89; SYSTEM_ICON_MAX_BYTES + 1]),
            Err(SystemIconError::TooLarge)
        );
    }

    #[test]
    fn builds_default_and_custom_system_config() {
        let default = build_system_config(None, None);
        assert_eq!(default.name, "BrainID");
        assert_eq!(default.icon_url, "/ui-assets/BrainID.svg");
        assert!(default.using_default_icon);
        assert_eq!(default.login_subtitle, "一个身份，连接每一次访问");
        assert_eq!(default.login_background, "default");
        assert_eq!(default.primary_color, "#ff7f16");
        assert_eq!(default.footer_text, "如遇登录问题，请联系系统管理员。");
        assert_eq!(default.copyright, "© BrainID 保留所有权利");
        assert_eq!(default.theme_mode, "system");
        assert!(default.show_footer);

        let meta = json!({
            "contentType": "image/png",
            "size": 128,
            "version": "v1"
        })
        .to_string();
        let custom = build_system_config(Some("Acme"), Some(&meta));
        assert_eq!(custom.name, "Acme");
        assert_eq!(
            custom.icon_url,
            "/apis/brainid.tolim.cn/v1/system/icon?v=v1"
        );
        assert!(!custom.using_default_icon);
    }

    #[test]
    fn serializes_ui_fields_in_public_system_config() {
        let config = build_system_config(Some("Acme"), None);
        let value = serde_json::to_value(&config).unwrap();
        assert_eq!(value["name"], "Acme");
        assert_eq!(value["loginSubtitle"], "一个身份，连接每一次访问");
        assert_eq!(value["loginBackground"], "default");
        assert_eq!(value["primaryColor"], "#ff7f16");
        assert_eq!(value["footerText"], "如遇登录问题，请联系系统管理员。");
        assert_eq!(value["copyright"], "© BrainID 保留所有权利");
        assert_eq!(value["themeMode"], "system");
        assert_eq!(value["showFooter"], true);

        let parsed: SystemConfigResult = serde_json::from_value(json!({
            "name": "Acme",
            "iconUrl": "/ui-assets/BrainID.svg",
            "defaultName": "BrainID",
            "defaultIconUrl": "/ui-assets/BrainID.svg",
            "usingDefaultIcon": true,
            "loginSubtitle": "Welcome back",
            "loginBackground": "night",
            "primaryColor": "#ff7f16",
            "footerText": "Help",
            "copyright": "Acme",
            "themeMode": "dark",
            "showFooter": false
        }))
        .unwrap();
        assert_eq!(parsed.login_subtitle, "Welcome back");
        assert_eq!(parsed.login_background, "night");
        assert_eq!(parsed.primary_color, "#ff7f16");
        assert_eq!(parsed.footer_text, "Help");
        assert_eq!(parsed.copyright, "Acme");
        assert_eq!(parsed.theme_mode, "dark");
        assert!(!parsed.show_footer);
        assert_eq!(
            parsed.ui_config(),
            SystemUiConfig {
                login_subtitle: "Welcome back".to_string(),
                login_background: "night".to_string(),
                primary_color: "#ff7f16".to_string(),
                footer_text: "Help".to_string(),
                copyright: "Acme".to_string(),
                theme_mode: "dark".to_string(),
                show_footer: false,
            }
        );
    }
}
