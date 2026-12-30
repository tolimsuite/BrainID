use serde::{Deserialize, Serialize};

pub const SYSTEM_UI_LOGIN_SUBTITLE_KEY: &str = "system.ui.login_subtitle";
pub const SYSTEM_UI_LOGIN_BACKGROUND_KEY: &str = "system.ui.login_background";
pub const SYSTEM_UI_PRIMARY_COLOR_KEY: &str = "system.ui.primary_color";
pub const SYSTEM_UI_FOOTER_TEXT_KEY: &str = "system.ui.footer_text";
pub const SYSTEM_UI_COPYRIGHT_KEY: &str = "system.ui.copyright";
pub const SYSTEM_UI_THEME_MODE_KEY: &str = "system.ui.theme_mode";
pub const SYSTEM_UI_SHOW_FOOTER_KEY: &str = "system.ui.show_footer";

pub const SYSTEM_UI_KEYS: &[&str] = &[
    SYSTEM_UI_LOGIN_SUBTITLE_KEY,
    SYSTEM_UI_LOGIN_BACKGROUND_KEY,
    SYSTEM_UI_PRIMARY_COLOR_KEY,
    SYSTEM_UI_FOOTER_TEXT_KEY,
    SYSTEM_UI_COPYRIGHT_KEY,
    SYSTEM_UI_THEME_MODE_KEY,
    SYSTEM_UI_SHOW_FOOTER_KEY,
];

pub const DEFAULT_THEME_MODE: &str = "system";
pub const DEFAULT_LOGIN_SUBTITLE: &str = "一个身份，连接每一次访问";
pub const DEFAULT_LOGIN_BACKGROUND: &str = "default";
pub const DEFAULT_PRIMARY_COLOR: &str = "#ff7f16";
pub const DEFAULT_FOOTER_TEXT: &str = "如遇登录问题，请联系系统管理员。";
pub const DEFAULT_COPYRIGHT: &str = "© BrainID 保留所有权利";
pub const LOGIN_BACKGROUND_PRESETS: &[&str] = &["default", "warm", "ocean", "forest", "night"];
pub const THEME_COLOR_PRESETS: &[&str] = &["#ff7f16", "#1677ff", "#2f9e77", "#8c6ab2", "#e5484d"];
pub const SYSTEM_UI_TITLE_MAX_LENGTH: usize = 120;
pub const SYSTEM_UI_TEXT_MAX_LENGTH: usize = 300;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum SystemUiConfigError {
    TextTooLong,
    TextInvalid,
    BackgroundInvalid,
    ColorInvalid,
    ThemeModeInvalid,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct SystemUiConfig {
    pub login_subtitle: String,
    pub login_background: String,
    pub primary_color: String,
    pub footer_text: String,
    pub copyright: String,
    pub theme_mode: String,
    pub show_footer: bool,
}

impl Default for SystemUiConfig {
    fn default() -> Self {
        Self {
            login_subtitle: DEFAULT_LOGIN_SUBTITLE.to_string(),
            login_background: DEFAULT_LOGIN_BACKGROUND.to_string(),
            primary_color: DEFAULT_PRIMARY_COLOR.to_string(),
            footer_text: DEFAULT_FOOTER_TEXT.to_string(),
            copyright: DEFAULT_COPYRIGHT.to_string(),
            theme_mode: DEFAULT_THEME_MODE.to_string(),
            show_footer: true,
        }
    }
}

pub fn validate_ui_text(value: &str, max_length: usize) -> Result<String, SystemUiConfigError> {
    let trimmed = value.trim();
    if trimmed.chars().count() > max_length {
        return Err(SystemUiConfigError::TextTooLong);
    }
    if trimmed
        .chars()
        .any(|character| character.is_control() || character == '<' || character == '>')
    {
        return Err(SystemUiConfigError::TextInvalid);
    }
    Ok(trimmed.to_string())
}

pub fn validate_ui_background(value: &str) -> Result<String, SystemUiConfigError> {
    let normalized = value.trim().to_ascii_lowercase();
    if normalized.is_empty() || LOGIN_BACKGROUND_PRESETS.contains(&normalized.as_str()) {
        return Ok(normalized);
    }
    Err(SystemUiConfigError::BackgroundInvalid)
}

pub fn validate_ui_color(value: &str) -> Result<String, SystemUiConfigError> {
    let normalized = value.trim().to_ascii_lowercase();
    if normalized.is_empty() || THEME_COLOR_PRESETS.contains(&normalized.as_str()) {
        return Ok(normalized);
    }
    Err(SystemUiConfigError::ColorInvalid)
}

pub fn normalize_theme_mode(value: &str) -> Result<String, SystemUiConfigError> {
    match value.trim() {
        "light" | "dark" | "system" => Ok(value.trim().to_string()),
        _ => Err(SystemUiConfigError::ThemeModeInvalid),
    }
}

fn defaulted_text(
    lookup: &impl Fn(&str) -> Option<String>,
    key: &str,
    max_length: usize,
    default: &str,
) -> String {
    lookup(key)
        .and_then(|value| validate_ui_text(&value, max_length).ok())
        .filter(|value| !value.is_empty())
        .unwrap_or_else(|| default.to_string())
}

pub fn resolve_system_ui_config(lookup: impl Fn(&str) -> Option<String>) -> SystemUiConfig {
    let login_subtitle = defaulted_text(
        &lookup,
        SYSTEM_UI_LOGIN_SUBTITLE_KEY,
        SYSTEM_UI_TITLE_MAX_LENGTH,
        DEFAULT_LOGIN_SUBTITLE,
    );
    let login_background = lookup(SYSTEM_UI_LOGIN_BACKGROUND_KEY)
        .and_then(|value| validate_ui_background(&value).ok())
        .filter(|value| !value.is_empty())
        .unwrap_or_else(|| DEFAULT_LOGIN_BACKGROUND.to_string());
    let primary_color = lookup(SYSTEM_UI_PRIMARY_COLOR_KEY)
        .and_then(|value| validate_ui_color(&value).ok())
        .filter(|value| !value.is_empty())
        .unwrap_or_else(|| DEFAULT_PRIMARY_COLOR.to_string());
    let footer_text = defaulted_text(
        &lookup,
        SYSTEM_UI_FOOTER_TEXT_KEY,
        SYSTEM_UI_TEXT_MAX_LENGTH,
        DEFAULT_FOOTER_TEXT,
    );
    let copyright = defaulted_text(
        &lookup,
        SYSTEM_UI_COPYRIGHT_KEY,
        SYSTEM_UI_TEXT_MAX_LENGTH,
        DEFAULT_COPYRIGHT,
    );
    let theme_mode = lookup(SYSTEM_UI_THEME_MODE_KEY)
        .and_then(|value| normalize_theme_mode(&value).ok())
        .unwrap_or_else(|| DEFAULT_THEME_MODE.to_string());
    let show_footer = lookup(SYSTEM_UI_SHOW_FOOTER_KEY)
        .and_then(|value| match value.trim().to_ascii_lowercase().as_str() {
            "true" => Some(true),
            "false" => Some(false),
            _ => None,
        })
        .unwrap_or(true);
    SystemUiConfig {
        login_subtitle,
        login_background,
        primary_color,
        footer_text,
        copyright,
        theme_mode,
        show_footer,
    }
}

#[cfg(test)]
mod tests {
    use std::collections::HashMap;

    use super::*;

    #[test]
    fn defaults_include_visible_copy_and_presets() {
        let config = SystemUiConfig::default();
        assert_eq!(config.login_subtitle, DEFAULT_LOGIN_SUBTITLE);
        assert_eq!(config.login_background, "default");
        assert_eq!(config.primary_color, DEFAULT_PRIMARY_COLOR);
        assert_eq!(config.footer_text, DEFAULT_FOOTER_TEXT);
        assert_eq!(config.copyright, DEFAULT_COPYRIGHT);
        assert_eq!(config.theme_mode, "system");
        assert!(config.show_footer);
    }

    #[test]
    fn validates_ui_text_limits_and_characters() {
        assert_eq!(
            validate_ui_text("  Welcome  ", SYSTEM_UI_TITLE_MAX_LENGTH),
            Ok("Welcome".to_string())
        );
        assert_eq!(
            validate_ui_text(
                &"a".repeat(SYSTEM_UI_TITLE_MAX_LENGTH + 1),
                SYSTEM_UI_TITLE_MAX_LENGTH
            ),
            Err(SystemUiConfigError::TextTooLong)
        );
        assert_eq!(
            validate_ui_text("<b>Welcome</b>", SYSTEM_UI_TITLE_MAX_LENGTH),
            Err(SystemUiConfigError::TextInvalid)
        );
        assert_eq!(
            validate_ui_text("line\nbreak", SYSTEM_UI_TITLE_MAX_LENGTH),
            Err(SystemUiConfigError::TextInvalid)
        );
        assert_eq!(
            validate_ui_text("", SYSTEM_UI_TITLE_MAX_LENGTH),
            Ok(String::new())
        );
    }

    #[test]
    fn validates_background_and_theme_color_presets() {
        for preset in LOGIN_BACKGROUND_PRESETS {
            assert_eq!(validate_ui_background(preset), Ok((*preset).to_string()));
        }
        assert_eq!(validate_ui_background(" Warm "), Ok("warm".to_string()));
        assert_eq!(validate_ui_background(""), Ok(String::new()));
        assert_eq!(
            validate_ui_background("https://example.com/a.png"),
            Err(SystemUiConfigError::BackgroundInvalid)
        );
        assert_eq!(
            validate_ui_background("gradient"),
            Err(SystemUiConfigError::BackgroundInvalid)
        );
        for color in THEME_COLOR_PRESETS {
            assert_eq!(validate_ui_color(color), Ok((*color).to_string()));
        }
        assert_eq!(validate_ui_color(" #FF7F16 "), Ok("#ff7f16".to_string()));
        assert_eq!(validate_ui_color(""), Ok(String::new()));
        assert_eq!(
            validate_ui_color("#123456"),
            Err(SystemUiConfigError::ColorInvalid)
        );
        assert_eq!(
            validate_ui_color("orange"),
            Err(SystemUiConfigError::ColorInvalid)
        );
    }

    #[test]
    fn validates_theme_modes() {
        assert_eq!(normalize_theme_mode("light"), Ok("light".to_string()));
        assert_eq!(normalize_theme_mode("dark"), Ok("dark".to_string()));
        assert_eq!(normalize_theme_mode("system"), Ok("system".to_string()));
        assert_eq!(
            normalize_theme_mode("auto"),
            Err(SystemUiConfigError::ThemeModeInvalid)
        );
        assert_eq!(
            normalize_theme_mode(""),
            Err(SystemUiConfigError::ThemeModeInvalid)
        );
    }

    #[test]
    fn resolves_custom_values_and_ignores_invalid_stored_values() {
        let stored: HashMap<&str, String> = HashMap::from([
            (
                SYSTEM_UI_LOGIN_SUBTITLE_KEY,
                "Sign in to continue".to_string(),
            ),
            (SYSTEM_UI_LOGIN_BACKGROUND_KEY, "ocean".to_string()),
            (SYSTEM_UI_PRIMARY_COLOR_KEY, "#1677ff".to_string()),
            (SYSTEM_UI_FOOTER_TEXT_KEY, "Need help?".to_string()),
            (SYSTEM_UI_COPYRIGHT_KEY, "© Acme".to_string()),
            (SYSTEM_UI_THEME_MODE_KEY, "dark".to_string()),
            (SYSTEM_UI_SHOW_FOOTER_KEY, "false".to_string()),
        ]);
        let resolved = resolve_system_ui_config(|key| stored.get(key).cloned());
        assert_eq!(resolved.login_subtitle, "Sign in to continue");
        assert_eq!(resolved.login_background, "ocean");
        assert_eq!(resolved.primary_color, "#1677ff");
        assert_eq!(resolved.footer_text, "Need help?");
        assert_eq!(resolved.copyright, "© Acme");
        assert_eq!(resolved.theme_mode, "dark");
        assert!(!resolved.show_footer);

        let invalid: HashMap<&str, String> = HashMap::from([
            (SYSTEM_UI_LOGIN_SUBTITLE_KEY, "bad\nsubtitle".to_string()),
            (SYSTEM_UI_LOGIN_BACKGROUND_KEY, "image.png".to_string()),
            (SYSTEM_UI_PRIMARY_COLOR_KEY, "#12345".to_string()),
            (SYSTEM_UI_FOOTER_TEXT_KEY, "x".repeat(301)),
            (SYSTEM_UI_COPYRIGHT_KEY, "a<b".to_string()),
            (SYSTEM_UI_THEME_MODE_KEY, "auto".to_string()),
            (SYSTEM_UI_SHOW_FOOTER_KEY, "maybe".to_string()),
        ]);
        let resolved = resolve_system_ui_config(|key| invalid.get(key).cloned());
        assert_eq!(resolved, SystemUiConfig::default());

        let empty: HashMap<&str, String> = HashMap::from([
            (SYSTEM_UI_LOGIN_SUBTITLE_KEY, "  ".to_string()),
            (SYSTEM_UI_LOGIN_BACKGROUND_KEY, "".to_string()),
            (SYSTEM_UI_PRIMARY_COLOR_KEY, "".to_string()),
            (SYSTEM_UI_FOOTER_TEXT_KEY, "".to_string()),
            (SYSTEM_UI_COPYRIGHT_KEY, "".to_string()),
        ]);
        let resolved = resolve_system_ui_config(|key| empty.get(key).cloned());
        assert_eq!(resolved, SystemUiConfig::default());
    }
}
