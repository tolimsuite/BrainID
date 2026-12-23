use chrono::{DateTime, Utc};
use uuid::Uuid;

use brainid_application_saml::SamlProtocolConfig;
use brainid_communal::enums::app::{SamlNameIdFormat, SamlNameIdValueType};

use crate::error::SamlAuthenticationException;
use crate::message::{build_logout_request, build_logout_response};
use crate::urls::SamlEndpointUrls;
use crate::user::SamlUser;

fn has_text(value: Option<&str>) -> bool {
    value.is_some_and(|text| !text.trim().is_empty())
}

#[derive(Debug, Default, Clone, Copy)]
pub struct SamlLogoutMessageGenerator;

impl SamlLogoutMessageGenerator {
    pub fn new() -> Self {
        Self
    }

    pub fn generate_logout_request_at(
        &self,
        idp_entity_id: &str,
        slo_url: Option<&str>,
        name_id_value: &str,
        name_id_format: &str,
        now: DateTime<Utc>,
    ) -> Result<String, SamlAuthenticationException> {
        let destination = require_slo_url(slo_url)?;
        if !has_text(Some(name_id_value)) {
            return Err(SamlAuthenticationException::name_id_missing());
        }
        Ok(build_logout_request(
            idp_entity_id,
            destination,
            &format!("_{}", Uuid::new_v4()),
            now,
            name_id_value,
            name_id_format,
        ))
    }

    pub fn generate_logout_request(
        &self,
        config: &SamlProtocolConfig,
        user: &SamlUser,
        urls: &SamlEndpointUrls,
    ) -> Result<String, SamlAuthenticationException> {
        let value_type = config
            .name_id_value_type
            .unwrap_or(SamlNameIdValueType::Username);
        let name_id_value = user
            .name_id_value(value_type)
            .ok_or_else(SamlAuthenticationException::name_id_missing)?;
        let format = config
            .name_id_format
            .unwrap_or(SamlNameIdFormat::Unspecified);
        self.generate_logout_request_at(
            &urls.entity_id(&config.app_code),
            config.slo_url.as_deref(),
            name_id_value,
            format.uri(),
            Utc::now(),
        )
    }

    pub fn generate_logout_response_at(
        &self,
        idp_entity_id: &str,
        slo_url: Option<&str>,
        in_response_to: Option<&str>,
        now: DateTime<Utc>,
    ) -> Result<String, SamlAuthenticationException> {
        let destination = require_slo_url(slo_url)?;
        Ok(build_logout_response(
            idp_entity_id,
            destination,
            &format!("_{}", Uuid::new_v4()),
            now,
            in_response_to,
        ))
    }

    pub fn generate_logout_response(
        &self,
        config: &SamlProtocolConfig,
        in_response_to: Option<&str>,
        urls: &SamlEndpointUrls,
    ) -> Result<String, SamlAuthenticationException> {
        self.generate_logout_response_at(
            &urls.entity_id(&config.app_code),
            config.slo_url.as_deref(),
            in_response_to,
            Utc::now(),
        )
    }
}

fn require_slo_url(slo_url: Option<&str>) -> Result<&str, SamlAuthenticationException> {
    slo_url
        .filter(|value| !value.trim().is_empty())
        .ok_or_else(SamlAuthenticationException::slo_not_configured)
}
