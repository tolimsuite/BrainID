use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::security::savedredirect::{Parameter, SavedRedirect};
use brainid_support::util::http_url;

use crate::policy::AuthenticationPolicyDecision;

pub const REQUIRE_USER_BIND: &str = "require_user_bind";
pub const REQUIRE_MFA: &str = "require_mfa";
pub const LOGIN_DENIED: &str = "login_denied";
pub const BIND_AFTER_AUTH_ATTRIBUTE: &str = "bind_after_auth";
pub const BIND_REDIRECT_ATTRIBUTE: &str = "bind_redirect";

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum AuthenticationKind {
    Password,
    Otp {
        factor_type: String,
    },
    IdentityProvider {
        provider_type: String,
        provider_name: String,
    },
    IdentityProviderNotBind,
}

impl AuthenticationKind {
    pub fn provider_type(&self) -> Option<String> {
        match self {
            Self::Password => Some("username_password".to_string()),
            Self::Otp { factor_type } => Some(factor_type.clone()),
            Self::IdentityProvider { provider_type, .. } => Some(provider_type.clone()),
            Self::IdentityProviderNotBind => None,
        }
    }

    pub fn provider_name(&self) -> Option<String> {
        match self {
            Self::Password => Some("Username password".to_string()),
            Self::Otp { .. } => Some(String::new()),
            Self::IdentityProvider { provider_name, .. } => Some(provider_name.clone()),
            Self::IdentityProviderNotBind => None,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct LoginAuthentication {
    pub user_id: String,
    pub username: String,
    pub kind: AuthenticationKind,
    pub need_change_password: bool,
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct LoginContext {
    pub is_html_request: bool,
    pub remember_me: bool,
    pub bind_after_auth: bool,
    pub bind_redirect: bool,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum LoginSuccessOutcome {
    RequireUserBindJson,
    RequireUserBindPopup,
    PolicyDeniedPopup,
    PolicyDeniedJson,
    RequireMfa { is_html: bool, remember_me: bool },
    Complete { bind_redirect: bool },
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct LoginSuccessPlan {
    pub outcome: LoginSuccessOutcome,
    pub clear_authentication_state: bool,
    pub clear_bind_redirect: bool,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum LoginSuccessStep {
    Return(LoginSuccessPlan),
    EvaluatePolicy,
}

/// First half of `SsoAuthenticationSuccessHandler.onAuthenticationSuccess`.
pub fn login_success_before_policy(
    authentication: &LoginAuthentication,
    context: &LoginContext,
) -> LoginSuccessStep {
    if authentication.kind == AuthenticationKind::IdentityProviderNotBind {
        return LoginSuccessStep::Return(LoginSuccessPlan {
            outcome: if context.is_html_request {
                LoginSuccessOutcome::RequireUserBindPopup
            } else {
                LoginSuccessOutcome::RequireUserBindJson
            },
            clear_authentication_state: false,
            clear_bind_redirect: false,
        });
    }
    if context.bind_after_auth {
        return LoginSuccessStep::Return(LoginSuccessPlan {
            outcome: LoginSuccessOutcome::Complete {
                bind_redirect: context.bind_redirect,
            },
            clear_authentication_state: false,
            clear_bind_redirect: false,
        });
    }
    LoginSuccessStep::EvaluatePolicy
}

/// Second half of `SsoAuthenticationSuccessHandler.onAuthenticationSuccess` after policy evaluation.
pub fn login_success_after_policy(
    context: &LoginContext,
    decision: &AuthenticationPolicyDecision,
) -> LoginSuccessPlan {
    if !decision.allowed() {
        let popup = context.is_html_request && context.bind_redirect;
        return LoginSuccessPlan {
            outcome: if popup {
                LoginSuccessOutcome::PolicyDeniedPopup
            } else {
                LoginSuccessOutcome::PolicyDeniedJson
            },
            clear_authentication_state: true,
            clear_bind_redirect: true,
        };
    }
    if decision.mfa_required() {
        return LoginSuccessPlan {
            outcome: LoginSuccessOutcome::RequireMfa {
                is_html: context.is_html_request,
                remember_me: context.remember_me,
            },
            clear_authentication_state: true,
            clear_bind_redirect: false,
        };
    }
    LoginSuccessPlan {
        outcome: LoginSuccessOutcome::Complete {
            bind_redirect: context.bind_redirect,
        },
        clear_authentication_state: false,
        clear_bind_redirect: false,
    }
}

/// Cleanup required when policy evaluation fails (the legacy handler rethrows after cleanup).
pub fn login_success_policy_error_cleanup() -> (bool, bool) {
    (true, true)
}

/// Mirrors legacy's `remember-me` parameter handling.
pub fn remember_me_requested(value: Option<&str>) -> bool {
    value.is_some_and(|value| {
        value.eq_ignore_ascii_case("true")
            || value.eq_ignore_ascii_case("on")
            || value.eq_ignore_ascii_case("yes")
            || value == "1"
    })
}

pub const INTERNAL_AUTHORIZE_PATH: &str = "/oauth2/authorize";
pub const INTERNAL_DEVICE_AUTHORIZATION_PATH: &str = "/oauth2/device_authorization";
pub const INTERNAL_DEVICE_VERIFICATION_PATH: &str = "/oauth2/device_verification";
pub const OAUTH2_AUTHORIZATION_SUFFIX: &str = "/oauth2/auth";
pub const DEVICE_AUTHORIZATION_SUFFIX: &str = "/oauth2/device_authorization";
pub const DEVICE_VERIFICATION_SUFFIX: &str = "/oauth2/device_verification";
pub const AUTHORIZE_PATH_PREFIX: &str = "/apis/brainid.tolim.cn/v1/authorize/";

pub fn is_authorize_request(method: &str, path: &str) -> bool {
    let method = method.to_ascii_uppercase();
    let exact = |expected: &str| method == expected;
    if (exact("GET") || exact("POST")) && path == INTERNAL_AUTHORIZE_PATH {
        return true;
    }
    if exact("POST") && path == INTERNAL_DEVICE_AUTHORIZATION_PATH {
        return true;
    }
    if (exact("GET") || exact("POST")) && path == INTERNAL_DEVICE_VERIFICATION_PATH {
        return true;
    }
    if app_route_matches(path, OAUTH2_AUTHORIZATION_SUFFIX) && (exact("GET") || exact("POST")) {
        return true;
    }
    if app_route_matches(path, DEVICE_AUTHORIZATION_SUFFIX) && exact("POST") {
        return true;
    }
    app_route_matches(path, DEVICE_VERIFICATION_SUFFIX) && (exact("GET") || exact("POST"))
}

fn app_route_matches(path: &str, suffix: &str) -> bool {
    let Some(rest) = path.strip_prefix(AUTHORIZE_PATH_PREFIX) else {
        return false;
    };
    let Some(app_code) = rest.strip_suffix(suffix) else {
        return false;
    };
    !app_code.is_empty() && !app_code.contains('/')
}

pub fn should_redirect_to_reset_password(
    method: &str,
    path: &str,
    need_change_password: bool,
) -> bool {
    need_change_password && is_authorize_request(method, path)
}

/// Rebuilds legacy's `SavedRequest.getRedirectUrl()` from the Rust saved-redirect model.
pub fn saved_redirect_url(saved: &SavedRedirect) -> Option<String> {
    let action = saved
        .action
        .as_deref()
        .filter(|value| !value.trim().is_empty())?;
    let has_query = action.contains('?');
    let url = if let Some(raw_query) = saved.raw_query.as_deref().filter(|query| !query.is_empty())
    {
        format!("{action}{}{raw_query}", if has_query { '&' } else { '?' })
    } else if saved.parameters.is_empty() {
        action.to_string()
    } else {
        let query = saved
            .parameters
            .iter()
            .map(encode_parameter)
            .collect::<Vec<_>>()
            .join("&");
        format!("{action}{}{query}", if has_query { '&' } else { '?' })
    };
    Some(with_continue_marker(url))
}

/// legacy Security's `DefaultSavedRequest` appends its `continue` matching parameter to the redirect.
fn with_continue_marker(url: String) -> String {
    let has_continue = url.split_once('?').is_some_and(|(_, query)| {
        query
            .split('&')
            .any(|pair| pair.split('=').next() == Some("continue"))
    });
    if has_continue {
        return url;
    }
    let separator = if url.contains('?') { '&' } else { '?' };
    format!("{url}{separator}continue")
}

fn encode_parameter(parameter: &Parameter) -> String {
    format!(
        "{}={}",
        encode_query_component(&parameter.key),
        encode_query_component(&parameter.value)
    )
}

fn encode_query_component(value: &str) -> String {
    let mut encoded = String::new();
    for byte in value.as_bytes() {
        match byte {
            b'A'..=b'Z' | b'a'..=b'z' | b'0'..=b'9' | b'-' | b'_' | b'.' | b'~' => {
                encoded.push(*byte as char);
            }
            b' ' => encoded.push_str("%20"),
            _ => encoded.push_str(&format!("%{byte:02X}")),
        }
    }
    encoded
}

/// Port of `LoginContinueController.continueLogin` without servlet IO.
pub fn continue_redirect(
    saved: Option<&SavedRedirect>,
    uc_public_base_url: &str,
) -> Result<String, BrainIdException> {
    if let Some(saved) = saved
        && let Some(url) = saved_redirect_url(saved)
    {
        return Ok(url);
    }
    if uc_public_base_url.trim().is_empty() {
        return Err(BrainIdException::with_status(
            Messages::get0("error.auth.login.no_pending_authorization"),
            400,
        ));
    }
    Ok(http_url::format(uc_public_base_url))
}

#[cfg(test)]
mod tests {
    use super::*;

    fn password_login() -> LoginAuthentication {
        LoginAuthentication {
            user_id: "user-1".into(),
            username: "alice".into(),
            kind: AuthenticationKind::Password,
            need_change_password: false,
        }
    }

    fn json_context(remember_me: bool) -> LoginContext {
        LoginContext {
            is_html_request: false,
            remember_me,
            bind_after_auth: false,
            bind_redirect: false,
        }
    }

    #[test]
    fn requires_mfa_clears_authentication_and_starts_a_remembered_challenge() {
        let decision = AuthenticationPolicyDecision::allow_with_mfa("policy-1");
        let plan = login_success_after_policy(&json_context(true), &decision);
        assert_eq!(
            plan.outcome,
            LoginSuccessOutcome::RequireMfa {
                is_html: false,
                remember_me: true
            }
        );
        assert!(plan.clear_authentication_state);
        assert!(!plan.clear_bind_redirect);
    }

    #[test]
    fn denies_sign_in_with_a_json_policy_denial() {
        let decision = AuthenticationPolicyDecision::deny("deny-policy");
        let plan = login_success_after_policy(&json_context(true), &decision);
        assert_eq!(plan.outcome, LoginSuccessOutcome::PolicyDeniedJson);
        assert!(plan.clear_authentication_state);
        assert!(plan.clear_bind_redirect);
    }

    #[test]
    fn skips_policy_when_an_already_authenticated_user_binds_an_identity_provider() {
        let context = LoginContext {
            is_html_request: true,
            remember_me: false,
            bind_after_auth: true,
            bind_redirect: true,
        };
        let step = login_success_before_policy(&password_login(), &context);
        let LoginSuccessStep::Return(plan) = step else {
            panic!("bind-after-auth must skip policy evaluation");
        };
        assert_eq!(
            plan.outcome,
            LoginSuccessOutcome::Complete {
                bind_redirect: true
            }
        );
        assert!(!plan.clear_authentication_state);
    }

    #[test]
    fn returns_a_policy_denial_to_an_idp_popup_through_post_message_outcome() {
        let context = LoginContext {
            is_html_request: true,
            remember_me: false,
            bind_after_auth: false,
            bind_redirect: true,
        };
        let plan = login_success_after_policy(&context, &AuthenticationPolicyDecision::deny("d"));
        assert_eq!(plan.outcome, LoginSuccessOutcome::PolicyDeniedPopup);
        assert!(plan.clear_bind_redirect);
        assert!(plan.clear_authentication_state);
    }

    #[test]
    fn unbound_identity_returns_require_user_bind_for_json_and_html() {
        let authentication = LoginAuthentication {
            user_id: "".into(),
            username: "".into(),
            kind: AuthenticationKind::IdentityProviderNotBind,
            need_change_password: false,
        };
        let json = login_success_before_policy(&authentication, &json_context(false));
        assert_eq!(
            json,
            LoginSuccessStep::Return(LoginSuccessPlan {
                outcome: LoginSuccessOutcome::RequireUserBindJson,
                clear_authentication_state: false,
                clear_bind_redirect: false,
            })
        );
        let mut context = json_context(false);
        context.is_html_request = true;
        let html = login_success_before_policy(&authentication, &context);
        assert!(matches!(
            html,
            LoginSuccessStep::Return(LoginSuccessPlan {
                outcome: LoginSuccessOutcome::RequireUserBindPopup,
                ..
            })
        ));
    }

    #[test]
    fn policy_error_requires_full_authentication_and_bind_redirect_cleanup() {
        assert_eq!(login_success_policy_error_cleanup(), (true, true));
    }

    #[test]
    fn detects_remember_me_values_like_legacy() {
        for value in ["true", "TRUE", "on", "On", "yes", "YES", "1"] {
            assert!(remember_me_requested(Some(value)));
        }
        for value in [None, Some(""), Some("0"), Some("false"), Some("no")] {
            assert!(!remember_me_requested(value));
        }
    }

    #[test]
    fn redirects_authorize_requests_when_password_reset_is_required() {
        assert!(should_redirect_to_reset_password(
            "GET",
            "/oauth2/authorize",
            true
        ));
        assert!(!should_redirect_to_reset_password(
            "GET",
            "/oauth2/authorize",
            false
        ));
        assert!(!should_redirect_to_reset_password(
            "GET",
            "/apis/brainid.tolim.cn/v1/session/current_status",
            true
        ));
    }

    #[test]
    fn redirects_all_internal_and_device_authorization_paths() {
        let cases = [
            ("POST", "/oauth2/device_authorization"),
            ("GET", "/oauth2/device_verification"),
            ("POST", "/oauth2/device_verification"),
            (
                "POST",
                "/apis/brainid.tolim.cn/v1/authorize/app/oauth2/device_authorization",
            ),
            (
                "GET",
                "/apis/brainid.tolim.cn/v1/authorize/app/oauth2/device_verification",
            ),
            (
                "POST",
                "/apis/brainid.tolim.cn/v1/authorize/app/oauth2/device_verification",
            ),
            (
                "GET",
                "/apis/brainid.tolim.cn/v1/authorize/sample-app/oauth2/auth",
            ),
            (
                "POST",
                "/apis/brainid.tolim.cn/v1/authorize/sample-app/oauth2/auth",
            ),
        ];
        for (method, path) in cases {
            assert!(
                should_redirect_to_reset_password(method, path, true),
                "{method} {path}"
            );
            assert!(!should_redirect_to_reset_password(method, path, false));
        }
    }

    #[test]
    fn login_continue_redirects_to_uc_when_no_authorization_request_is_pending() {
        assert_eq!(
            continue_redirect(None, "https://id.example.com").unwrap(),
            "https://id.example.com"
        );
    }

    #[test]
    fn login_continue_rejects_request_without_configured_fallback() {
        let error = continue_redirect(None, " ").unwrap_err();
        assert_eq!(error.http_status(), 400);
        assert_eq!(
            error.description(),
            Messages::get0("error.auth.login.no_pending_authorization")
        );
    }

    #[test]
    fn login_continue_redirects_to_a_saved_authorization_request() {
        let saved = SavedRedirect {
            action: Some("https://sso.example.com/oauth2/authorize".into()),
            raw_query: Some("response_type=code&state=state-1".into()),
            method: "GET".into(),
            parameters: vec![],
        };
        assert_eq!(
            continue_redirect(Some(&saved), "https://id.example.com").unwrap(),
            "https://sso.example.com/oauth2/authorize?response_type=code&state=state-1&continue"
        );
    }

    #[test]
    fn saved_redirect_parameters_are_percent_encoded() {
        let saved = SavedRedirect {
            action: Some("/apps".into()),
            raw_query: None,
            method: "GET".into(),
            parameters: vec![Parameter::new("next", "a b/c")],
        };
        assert_eq!(
            saved_redirect_url(&saved).unwrap(),
            "/apps?next=a%20b%2Fc&continue"
        );
    }

    #[test]
    fn saved_redirect_does_not_duplicate_continue_parameter() {
        let saved = SavedRedirect {
            action: Some("/apps".into()),
            raw_query: Some("continue&next=1".into()),
            method: "GET".into(),
            parameters: vec![],
        };
        assert_eq!(saved_redirect_url(&saved).unwrap(), "/apps?continue&next=1");
    }
}
