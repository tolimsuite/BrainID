use base64::Engine;
use base64::engine::general_purpose::STANDARD;

use brainid_application_saml::SamlProtocolConfig;
use brainid_communal::enums::app::SamlNameIdFormat;

use crate::constant::{
    DSIG_NS, POST_BINDING, REDIRECT_BINDING, SAML_METADATA_NS, SAML_PROTOCOL_NS,
};
use crate::credentials::load_certificate_der;
use crate::error::SamlAuthenticationException;
use crate::urls::SamlEndpointUrls;
use crate::xml_security::{escape_attribute_value, escape_text_value};

pub struct SamlMetadataGenerator;

impl SamlMetadataGenerator {
    pub fn generate(
        &self,
        config: &SamlProtocolConfig,
        urls: &SamlEndpointUrls,
    ) -> Result<String, SamlAuthenticationException> {
        self.generate_with_values(
            &urls.entity_id(&config.app_code),
            &urls.sso_url(&config.app_code),
            &urls.slo_url(&config.app_code),
            config.signing_certificate.as_deref(),
            config.require_signed_requests == Some(true),
        )
    }

    pub fn generate_with_values(
        &self,
        entity_id: &str,
        sso_url: &str,
        slo_url: &str,
        signing_certificate: Option<&str>,
        require_signed_requests: bool,
    ) -> Result<String, SamlAuthenticationException> {
        let signing_certificate = signing_certificate
            .filter(|value| !value.trim().is_empty())
            .ok_or_else(SamlAuthenticationException::signing_certificate_missing)?;
        let certificate_der = load_certificate_der(signing_certificate)
            .map_err(|_| SamlAuthenticationException::metadata_generation_failed())?;
        let certificate = STANDARD.encode(certificate_der);
        let name_id_formats = [
            SamlNameIdFormat::Unspecified,
            SamlNameIdFormat::Email,
            SamlNameIdFormat::Persistent,
        ]
        .into_iter()
        .map(|format| {
            format!(
                "<md:NameIDFormat>{}</md:NameIDFormat>",
                escape_text_value(format.uri())
            )
        })
        .collect::<String>();
        Ok(format!(
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?><md:EntityDescriptor xmlns:md=\"{SAML_METADATA_NS}\" xmlns:ds=\"{DSIG_NS}\" entityID=\"{entity_id}\"><md:IDPSSODescriptor WantAuthnRequestsSigned=\"{want_signed}\" protocolSupportEnumeration=\"{SAML_PROTOCOL_NS}\"><md:KeyDescriptor use=\"signing\"><ds:KeyInfo><ds:X509Data><ds:X509Certificate>{certificate}</ds:X509Certificate></ds:X509Data></ds:KeyInfo></md:KeyDescriptor>{name_id_formats}<md:SingleSignOnService Binding=\"{REDIRECT_BINDING}\" Location=\"{sso_url}\"></md:SingleSignOnService><md:SingleSignOnService Binding=\"{POST_BINDING}\" Location=\"{sso_url_copy}\"></md:SingleSignOnService><md:SingleLogoutService Binding=\"{REDIRECT_BINDING}\" Location=\"{slo_url}\"></md:SingleLogoutService><md:SingleLogoutService Binding=\"{POST_BINDING}\" Location=\"{slo_url_copy}\"></md:SingleLogoutService></md:IDPSSODescriptor></md:EntityDescriptor>",
            entity_id = escape_attribute_value(entity_id),
            want_signed = require_signed_requests,
            sso_url = escape_attribute_value(sso_url),
            sso_url_copy = escape_attribute_value(sso_url),
            slo_url = escape_attribute_value(slo_url),
            slo_url_copy = escape_attribute_value(slo_url),
        ))
    }
}
