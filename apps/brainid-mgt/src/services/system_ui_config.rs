use brainid_core::system_ui_config::{
    SYSTEM_UI_COPYRIGHT_KEY, SYSTEM_UI_FOOTER_TEXT_KEY, SYSTEM_UI_KEYS,
    SYSTEM_UI_LOGIN_BACKGROUND_KEY, SYSTEM_UI_LOGIN_SUBTITLE_KEY, SYSTEM_UI_PRIMARY_COLOR_KEY,
    SYSTEM_UI_SHOW_FOOTER_KEY, SYSTEM_UI_TEXT_MAX_LENGTH, SYSTEM_UI_THEME_MODE_KEY,
    SYSTEM_UI_TITLE_MAX_LENGTH, SystemUiConfigError, normalize_theme_mode, validate_ui_background,
    validate_ui_color, validate_ui_text,
};
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use sqlx::PgPool;

use crate::handlers::db;
use crate::models::system_ui_config::SystemUiConfigSaveParam;

#[derive(Debug)]
pub enum SystemUiConfigSaveError {
    Validation(SystemUiConfigError),
    Database(sqlx::Error),
}

pub fn validation_exception(error: SystemUiConfigError) -> BrainIdException {
    let key = match error {
        SystemUiConfigError::TextTooLong => "validation.mgt.system_ui.text_too_long",
        SystemUiConfigError::TextInvalid => "validation.mgt.system_ui.text_invalid",
        SystemUiConfigError::BackgroundInvalid => "validation.mgt.system_ui.background_invalid",
        SystemUiConfigError::ColorInvalid => "validation.mgt.system_ui.color_invalid",
        SystemUiConfigError::ThemeModeInvalid => "validation.mgt.system_ui.theme_mode_invalid",
    };
    BrainIdException::with_status(Messages::get0(key), 400)
}

pub fn ui_settings_items(
    param: &SystemUiConfigSaveParam,
) -> Result<Vec<(&'static str, String)>, SystemUiConfigError> {
    let mut items = Vec::new();
    if let Some(value) = param.login_subtitle.as_deref() {
        items.push((
            SYSTEM_UI_LOGIN_SUBTITLE_KEY,
            validate_ui_text(value, SYSTEM_UI_TITLE_MAX_LENGTH)?,
        ));
    }
    if let Some(value) = param.login_background.as_deref() {
        items.push((
            SYSTEM_UI_LOGIN_BACKGROUND_KEY,
            validate_ui_background(value)?,
        ));
    }
    if let Some(value) = param.primary_color.as_deref() {
        items.push((SYSTEM_UI_PRIMARY_COLOR_KEY, validate_ui_color(value)?));
    }
    if let Some(value) = param.footer_text.as_deref() {
        items.push((
            SYSTEM_UI_FOOTER_TEXT_KEY,
            validate_ui_text(value, SYSTEM_UI_TEXT_MAX_LENGTH)?,
        ));
    }
    if let Some(value) = param.copyright.as_deref() {
        items.push((
            SYSTEM_UI_COPYRIGHT_KEY,
            validate_ui_text(value, SYSTEM_UI_TEXT_MAX_LENGTH)?,
        ));
    }
    if let Some(value) = param.theme_mode.as_deref() {
        items.push((SYSTEM_UI_THEME_MODE_KEY, normalize_theme_mode(value)?));
    }
    if let Some(value) = param.show_footer {
        items.push((
            SYSTEM_UI_SHOW_FOOTER_KEY,
            if value { "true" } else { "false" }.to_string(),
        ));
    }
    Ok(items)
}

pub fn validate_system_ui_save(
    param: &SystemUiConfigSaveParam,
) -> Result<Vec<(&'static str, String)>, BrainIdException> {
    ui_settings_items(param).map_err(validation_exception)
}

pub async fn save_system_ui_config(
    pool: &PgPool,
    param: &SystemUiConfigSaveParam,
    actor: &str,
) -> Result<(), SystemUiConfigSaveError> {
    let items = ui_settings_items(param).map_err(SystemUiConfigSaveError::Validation)?;
    let mut tx = pool
        .begin()
        .await
        .map_err(SystemUiConfigSaveError::Database)?;
    for (name, value) in &items {
        db::upsert_scalar_setting(&mut tx, name, value, actor)
            .await
            .map_err(SystemUiConfigSaveError::Database)?;
    }
    tx.commit()
        .await
        .map_err(SystemUiConfigSaveError::Database)?;
    Ok(())
}

pub async fn restore_system_ui_config(pool: &PgPool) -> Result<(), sqlx::Error> {
    let mut tx = pool.begin().await?;
    for key in SYSTEM_UI_KEYS {
        db::delete_setting_tx(&mut tx, key).await?;
    }
    tx.commit().await?;
    Ok(())
}

#[cfg(test)]
mod tests {
    use brainid_core::system_ui_config::SystemUiConfigError;
    use brainid_support::i18n::Messages;

    use super::{ui_settings_items, validation_exception};
    use crate::models::system_ui_config::SystemUiConfigSaveParam;

    #[test]
    fn builds_setting_items_only_for_provided_fields() {
        let param: SystemUiConfigSaveParam = serde_json::from_value(serde_json::json!({
            "loginSubtitle": "  Acme Portal  ",
            "loginBackground": " Warm ",
            "primaryColor": " #1677ff ",
            "themeMode": "dark",
            "showFooter": false
        }))
        .unwrap();
        let items = ui_settings_items(&param).unwrap();
        assert_eq!(
            items,
            vec![
                ("system.ui.login_subtitle", "Acme Portal".to_string()),
                ("system.ui.login_background", "warm".to_string()),
                ("system.ui.primary_color", "#1677ff".to_string()),
                ("system.ui.theme_mode", "dark".to_string()),
                ("system.ui.show_footer", "false".to_string()),
            ]
        );
    }

    #[test]
    fn accepts_empty_values_for_optional_ui_settings() {
        let param = SystemUiConfigSaveParam {
            login_subtitle: Some(String::new()),
            primary_color: Some(String::new()),
            ..Default::default()
        };
        let items = ui_settings_items(&param).unwrap();
        assert_eq!(
            items,
            vec![
                ("system.ui.login_subtitle", String::new()),
                ("system.ui.primary_color", String::new()),
            ]
        );
    }

    #[test]
    fn rejects_invalid_ui_values_and_maps_validation_messages() {
        let cases: Vec<(SystemUiConfigSaveParam, SystemUiConfigError, &str)> = vec![
            (
                SystemUiConfigSaveParam {
                    login_subtitle: Some("x".repeat(121)),
                    ..Default::default()
                },
                SystemUiConfigError::TextTooLong,
                "validation.mgt.system_ui.text_too_long",
            ),
            (
                SystemUiConfigSaveParam {
                    footer_text: Some("<b>footer</b>".to_string()),
                    ..Default::default()
                },
                SystemUiConfigError::TextInvalid,
                "validation.mgt.system_ui.text_invalid",
            ),
            (
                SystemUiConfigSaveParam {
                    login_background: Some("https://example.com/bg.png".to_string()),
                    ..Default::default()
                },
                SystemUiConfigError::BackgroundInvalid,
                "validation.mgt.system_ui.background_invalid",
            ),
            (
                SystemUiConfigSaveParam {
                    primary_color: Some("#123456".to_string()),
                    ..Default::default()
                },
                SystemUiConfigError::ColorInvalid,
                "validation.mgt.system_ui.color_invalid",
            ),
            (
                SystemUiConfigSaveParam {
                    theme_mode: Some("auto".to_string()),
                    ..Default::default()
                },
                SystemUiConfigError::ThemeModeInvalid,
                "validation.mgt.system_ui.theme_mode_invalid",
            ),
        ];
        for (param, expected_error, key) in cases {
            assert_eq!(ui_settings_items(&param).unwrap_err(), expected_error);
            let exception = validation_exception(expected_error);
            assert_eq!(exception.http_status(), 400);
            assert_eq!(exception.description(), Messages::get0(key));
        }
    }
}
