use chrono::{DateTime, SecondsFormat, Utc};
use roxmltree::{Document, Node};
use serde::{Deserialize, Serialize};

use crate::constant::{SAML_ASSERTION_NS, SAML_PROTOCOL_NS, STATUS_SUCCESS};
use crate::error::SamlAuthenticationException;
use crate::xml_security::{escape_attribute_value, escape_text_value};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct SamlAuthnRequest {
    pub id: Option<String>,
    pub issuer: Option<String>,
    pub destination: Option<String>,
    pub assertion_consumer_service_url: Option<String>,
    pub relay_state: Option<String>,
    pub issue_instant: Option<DateTime<Utc>>,
    #[serde(default)]
    pub force_authn: bool,
    #[serde(default)]
    pub is_passive: bool,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct SamlLogoutRequest {
    pub id: String,
    pub issuer: String,
    pub name_id: Option<String>,
    pub relay_state: Option<String>,
    pub issue_instant: DateTime<Utc>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct SamlLogoutResponse {
    pub id: String,
    pub issuer: String,
    pub relay_state: Option<String>,
    pub issue_instant: DateTime<Utc>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct SamlResponse {
    pub saml_response_base64: String,
    pub acs_url: String,
    pub relay_state: Option<String>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ParsedLogoutRequest {
    pub id: Option<String>,
    pub issuer: Option<String>,
    pub name_id: Option<String>,
    pub destination: Option<String>,
    pub issue_instant: Option<DateTime<Utc>>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ParsedLogoutResponse {
    pub id: Option<String>,
    pub issuer: Option<String>,
    pub destination: Option<String>,
    pub issue_instant: Option<DateTime<Utc>>,
}

pub fn format_instant(value: DateTime<Utc>) -> String {
    value.to_rfc3339_opts(SecondsFormat::Millis, true)
}

fn parse_issue_instant(
    value: Option<&str>,
) -> Result<Option<DateTime<Utc>>, SamlAuthenticationException> {
    match value {
        None => Ok(None),
        Some(value) => DateTime::parse_from_rfc3339(value)
            .map(|parsed| Some(parsed.with_timezone(&Utc)))
            .map_err(|_| SamlAuthenticationException::request_decode_failed()),
    }
}

fn parse_xml_boolean(value: Option<&str>) -> Result<bool, SamlAuthenticationException> {
    match value.map(str::trim) {
        None | Some("false") | Some("0") => Ok(false),
        Some("true") | Some("1") => Ok(true),
        Some(_) => Err(SamlAuthenticationException::invalid_request()),
    }
}

fn direct_child_text(node: Node<'_, '_>, namespace: &str, name: &str) -> Option<String> {
    node.children()
        .find(|child| {
            child.is_element()
                && child.tag_name().name() == name
                && child.tag_name().namespace() == Some(namespace)
        })
        .map(|child| {
            child
                .children()
                .filter(|child| child.is_text())
                .filter_map(|child| child.text())
                .collect()
        })
}

fn parse_document(xml: &str) -> Result<Document<'_>, SamlAuthenticationException> {
    crate::xml_security::parse_xml_bounded(xml)
        .map_err(|_| SamlAuthenticationException::request_decode_failed())
}

pub fn parse_authn_request(
    xml: &str,
    relay_state: Option<String>,
) -> Result<SamlAuthnRequest, SamlAuthenticationException> {
    let document = parse_document(xml)?;
    let root = document.root_element();
    if root.tag_name().name() != "AuthnRequest"
        || root.tag_name().namespace() != Some(SAML_PROTOCOL_NS)
    {
        return Err(SamlAuthenticationException::invalid_request());
    }
    let version_major = root
        .attribute("Version")
        .and_then(|value| value.split('.').next())
        .and_then(|value| value.parse::<u32>().ok());
    if version_major != Some(2) {
        return Err(SamlAuthenticationException::invalid_request());
    }
    Ok(SamlAuthnRequest {
        id: root.attribute("ID").map(str::to_string),
        issuer: direct_child_text(root, SAML_ASSERTION_NS, "Issuer"),
        destination: root.attribute("Destination").map(str::to_string),
        assertion_consumer_service_url: root
            .attribute("AssertionConsumerServiceURL")
            .map(str::to_string),
        relay_state,
        issue_instant: parse_issue_instant(root.attribute("IssueInstant"))?,
        force_authn: parse_xml_boolean(root.attribute("ForceAuthn"))?,
        is_passive: parse_xml_boolean(root.attribute("IsPassive"))?,
    })
}

pub fn parse_logout_request(xml: &str) -> Result<ParsedLogoutRequest, SamlAuthenticationException> {
    let document = parse_document(xml)?;
    let root = document.root_element();
    if root.tag_name().name() != "LogoutRequest"
        || root.tag_name().namespace() != Some(SAML_PROTOCOL_NS)
    {
        return Err(SamlAuthenticationException::invalid_request());
    }
    Ok(ParsedLogoutRequest {
        id: root.attribute("ID").map(str::to_string),
        issuer: direct_child_text(root, SAML_ASSERTION_NS, "Issuer"),
        name_id: direct_child_text(root, SAML_ASSERTION_NS, "NameID"),
        destination: root.attribute("Destination").map(str::to_string),
        issue_instant: parse_issue_instant(root.attribute("IssueInstant"))?,
    })
}

pub fn parse_logout_response(
    xml: &str,
) -> Result<ParsedLogoutResponse, SamlAuthenticationException> {
    let document = parse_document(xml)?;
    let root = document.root_element();
    if root.tag_name().name() != "LogoutResponse"
        || root.tag_name().namespace() != Some(SAML_PROTOCOL_NS)
    {
        return Err(SamlAuthenticationException::invalid_request());
    }
    Ok(ParsedLogoutResponse {
        id: root.attribute("ID").map(str::to_string),
        issuer: direct_child_text(root, SAML_ASSERTION_NS, "Issuer"),
        destination: root.attribute("Destination").map(str::to_string),
        issue_instant: parse_issue_instant(root.attribute("IssueInstant"))?,
    })
}

const XML_DECLARATION: &str = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>";

pub fn build_logout_request(
    idp_entity_id: &str,
    destination: &str,
    id: &str,
    issue_instant: DateTime<Utc>,
    name_id: &str,
    name_id_format: &str,
) -> String {
    format!(
        "{XML_DECLARATION}<saml2p:LogoutRequest xmlns:saml2p=\"{SAML_PROTOCOL_NS}\" xmlns:saml2=\"{SAML_ASSERTION_NS}\" ID=\"{id}\" Version=\"2.0\" IssueInstant=\"{issue_instant}\" Destination=\"{destination}\"><saml2:Issuer>{issuer}</saml2:Issuer><saml2:NameID Format=\"{format}\">{name_id}</saml2:NameID></saml2p:LogoutRequest>",
        id = escape_attribute_value(id),
        issue_instant = format_instant(issue_instant),
        destination = escape_attribute_value(destination),
        issuer = escape_text_value(idp_entity_id),
        format = escape_attribute_value(name_id_format),
        name_id = escape_text_value(name_id),
    )
}

pub fn build_logout_response(
    idp_entity_id: &str,
    destination: &str,
    id: &str,
    issue_instant: DateTime<Utc>,
    in_response_to: Option<&str>,
) -> String {
    let in_response_to = in_response_to
        .map(|value| format!(" InResponseTo=\"{}\"", escape_attribute_value(value)))
        .unwrap_or_default();
    format!(
        "{XML_DECLARATION}<saml2p:LogoutResponse xmlns:saml2p=\"{SAML_PROTOCOL_NS}\" xmlns:saml2=\"{SAML_ASSERTION_NS}\" ID=\"{id}\" Version=\"2.0\" IssueInstant=\"{issue_instant}\" Destination=\"{destination}\"{in_response_to}><saml2:Issuer>{issuer}</saml2:Issuer><saml2p:Status><saml2p:StatusCode Value=\"{STATUS_SUCCESS}\"></saml2p:StatusCode></saml2p:Status></saml2p:LogoutResponse>",
        id = escape_attribute_value(id),
        issue_instant = format_instant(issue_instant),
        destination = escape_attribute_value(destination),
        issuer = escape_text_value(idp_entity_id),
    )
}
