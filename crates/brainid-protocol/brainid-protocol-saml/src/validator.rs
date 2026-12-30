use std::sync::Arc;

use chrono::{DateTime, Duration, Utc};

use brainid_application_saml::SamlProtocolConfig;

use crate::constant::{MAX_FUTURE_SECONDS, MAX_PAST_SECONDS};
use crate::error::SamlAuthenticationException;
use crate::message::SamlAuthnRequest;
use crate::replay::SamlReplayCache;
use crate::urls::SamlEndpointUrls;

fn has_text(value: Option<&str>) -> bool {
    value.is_some_and(|text| !text.trim().is_empty())
}

pub struct SamlRequestValidator {
    replay_cache: Arc<dyn SamlReplayCache>,
}

impl SamlRequestValidator {
    pub fn new(replay_cache: Arc<dyn SamlReplayCache>) -> Self {
        Self { replay_cache }
    }

    #[allow(clippy::too_many_arguments)]
    pub fn validate_checks_at(
        &self,
        request: &SamlAuthnRequest,
        _app_id: &str,
        sp_entity_id: &str,
        acs_url: &str,
        expected_destination: &str,
        now: DateTime<Utc>,
    ) -> Result<(), SamlAuthenticationException> {
        let id = request.id.as_deref();
        let issuer = request.issuer.as_deref();
        let issue_instant = request
            .issue_instant
            .ok_or_else(SamlAuthenticationException::invalid_request)?;
        if !has_text(id) || !has_text(issuer) {
            return Err(SamlAuthenticationException::invalid_request());
        }
        if issue_instant < now - Duration::seconds(MAX_PAST_SECONDS)
            || issue_instant > now + Duration::seconds(MAX_FUTURE_SECONDS)
        {
            return Err(SamlAuthenticationException::request_expired());
        }
        if issuer != Some(sp_entity_id) {
            return Err(SamlAuthenticationException::invalid_issuer());
        }
        if has_text(request.destination.as_deref())
            && request.destination.as_deref() != Some(expected_destination)
        {
            return Err(SamlAuthenticationException::invalid_destination());
        }
        if has_text(request.assertion_consumer_service_url.as_deref())
            && request.assertion_consumer_service_url.as_deref() != Some(acs_url)
        {
            return Err(SamlAuthenticationException::invalid_acs());
        }
        Ok(())
    }

    #[allow(clippy::too_many_arguments)]
    pub fn validate_at(
        &self,
        request: &SamlAuthnRequest,
        app_id: &str,
        sp_entity_id: &str,
        acs_url: &str,
        expected_destination: &str,
        now: DateTime<Utc>,
    ) -> Result<(), SamlAuthenticationException> {
        self.validate_checks_at(
            request,
            app_id,
            sp_entity_id,
            acs_url,
            expected_destination,
            now,
        )?;
        let id = request.id.as_deref().unwrap_or_default();
        if !self.replay_cache.mark_processed(app_id, id) {
            return Err(SamlAuthenticationException::replayed_request());
        }
        Ok(())
    }

    pub fn validate_checks(
        &self,
        request: &SamlAuthnRequest,
        config: &SamlProtocolConfig,
        urls: &SamlEndpointUrls,
    ) -> Result<(), SamlAuthenticationException> {
        self.validate_checks_at(
            request,
            &config.app_id,
            config.sp_entity_id.as_deref().unwrap_or_default(),
            config.acs_url.as_deref().unwrap_or_default(),
            &urls.sso_url(&config.app_code),
            Utc::now(),
        )
    }

    pub fn validate(
        &self,
        request: &SamlAuthnRequest,
        config: &SamlProtocolConfig,
        urls: &SamlEndpointUrls,
    ) -> Result<(), SamlAuthenticationException> {
        self.validate_at(
            request,
            &config.app_id,
            config.sp_entity_id.as_deref().unwrap_or_default(),
            config.acs_url.as_deref().unwrap_or_default(),
            &urls.sso_url(&config.app_code),
            Utc::now(),
        )
    }

    pub fn validate_with_policy(
        &self,
        request: &SamlAuthnRequest,
        app_id: &str,
        sp_entity_id: &str,
        acs_url: &str,
        expected_destination: &str,
    ) -> Result<(), SamlAuthenticationException> {
        self.validate_at(
            request,
            app_id,
            sp_entity_id,
            acs_url,
            expected_destination,
            Utc::now(),
        )
    }
}
