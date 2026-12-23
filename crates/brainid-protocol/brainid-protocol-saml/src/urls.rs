use brainid_communal::constant::protocol_constants::{
    APP_CODE_VARIABLE,
    saml_endpoint_constants::{
        SAML_AUTHORIZE_BASE_PATH, SAML_METADATA_PATH, SAML_SLO_INIT_PATH, SAML_SLO_PATH,
        SAML_SSO_PATH,
    },
};

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct SamlEndpointUrls {
    base_url: String,
}

impl SamlEndpointUrls {
    pub fn new(base_url: impl Into<String>) -> Self {
        Self {
            base_url: base_url.into(),
        }
    }

    pub fn entity_id(&self, app_code: &str) -> String {
        self.substitute(SAML_AUTHORIZE_BASE_PATH, app_code)
    }

    pub fn metadata_url(&self, app_code: &str) -> String {
        self.substitute(SAML_METADATA_PATH, app_code)
    }

    pub fn sso_url(&self, app_code: &str) -> String {
        self.substitute(SAML_SSO_PATH, app_code)
    }

    pub fn slo_url(&self, app_code: &str) -> String {
        self.substitute(SAML_SLO_PATH, app_code)
    }

    pub fn slo_init_url(&self, app_code: &str) -> String {
        self.substitute(SAML_SLO_INIT_PATH, app_code)
    }

    fn substitute(&self, path: &str, app_code: &str) -> String {
        format!(
            "{}{}",
            self.base_url,
            path.replace(APP_CODE_VARIABLE, app_code)
        )
    }
}
