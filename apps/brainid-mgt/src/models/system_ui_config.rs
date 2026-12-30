use brainid_core::system_ui_config::SystemUiConfig;
use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct SystemUiConfigResult {
    pub login_subtitle: String,
    pub login_background: String,
    pub primary_color: String,
    pub footer_text: String,
    pub copyright: String,
    pub theme_mode: String,
    pub show_footer: bool,
}

impl From<SystemUiConfig> for SystemUiConfigResult {
    fn from(config: SystemUiConfig) -> Self {
        Self {
            login_subtitle: config.login_subtitle,
            login_background: config.login_background,
            primary_color: config.primary_color,
            footer_text: config.footer_text,
            copyright: config.copyright,
            theme_mode: config.theme_mode,
            show_footer: config.show_footer,
        }
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct SystemUiConfigSaveParam {
    pub login_subtitle: Option<String>,
    pub login_background: Option<String>,
    pub primary_color: Option<String>,
    pub footer_text: Option<String>,
    pub copyright: Option<String>,
    pub theme_mode: Option<String>,
    pub show_footer: Option<bool>,
}

#[cfg(test)]
mod tests {
    use brainid_core::system_ui_config::SystemUiConfig;
    use serde_json::json;

    use super::{SystemUiConfigResult, SystemUiConfigSaveParam};

    #[test]
    fn save_param_parses_partial_camel_case_payloads() {
        let param: SystemUiConfigSaveParam = serde_json::from_value(json!({
            "loginSubtitle": "Acme Portal",
            "themeMode": "dark",
            "showFooter": false
        }))
        .unwrap();
        assert_eq!(param.login_subtitle.as_deref(), Some("Acme Portal"));
        assert_eq!(param.theme_mode.as_deref(), Some("dark"));
        assert_eq!(param.show_footer, Some(false));
        assert_eq!(param.primary_color, None);
    }

    #[test]
    fn result_serializes_camel_case_fields() {
        let result = SystemUiConfigResult::from(SystemUiConfig::default());
        let value = serde_json::to_value(result).unwrap();
        assert_eq!(value["loginSubtitle"], "一个身份，连接每一次访问");
        assert_eq!(value["loginBackground"], "default");
        assert_eq!(value["primaryColor"], "#ff7f16");
        assert_eq!(value["footerText"], "如遇登录问题，请联系系统管理员。");
        assert_eq!(value["copyright"], "© BrainID 保留所有权利");
        assert_eq!(value["themeMode"], "system");
        assert_eq!(value["showFooter"], true);
    }
}
