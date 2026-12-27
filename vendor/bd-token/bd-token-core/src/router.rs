use std::sync::Arc;

use bd_token_adapter::context::BdRequest;

use crate::config::BdTokenConfig;
use crate::token_io;

type LoginIdValidator = Arc<dyn Fn(&str) -> bool + Send + Sync>;

pub fn match_path(path: &str, pattern: &str) -> bool {
    if pattern == "/**" {
        return true;
    }
    if let Some(prefix) = pattern.strip_suffix("/**") {
        return path.starts_with(prefix);
    }
    if let Some(suffix) = pattern.strip_prefix("*") {
        return path.ends_with(suffix);
    }

    if let Some(prefix) = pattern.strip_suffix("/*") {
        if !path.starts_with(prefix) {
            return false;
        }
        let rest = &path[prefix.len()..];
        if rest.is_empty() || rest == "/" {
            return true;
        }
        let rest = rest.trim_start_matches('/');
        return !rest.contains('/');
    }
    path == pattern
}

pub fn match_any(path: &str, patterns: &[&str]) -> bool {
    patterns.iter().any(|p| match_path(path, p))
}

pub fn need_auth(path: &str, include: &[&str], exclude: &[&str]) -> bool {
    match_any(path, include) && !match_any(path, exclude)
}

#[derive(Clone)]
pub struct PathAuthConfig {
    include: Vec<String>,

    exclude: Vec<String>,

    validator: Option<LoginIdValidator>,

    check_token_on_exclude: bool,
}

impl std::fmt::Debug for PathAuthConfig {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str("PathAuthConfig { .. }")
    }
}

impl PathAuthConfig {
    pub fn new() -> Self {
        Self {
            include: Vec::new(),
            exclude: Vec::new(),
            validator: None,
            check_token_on_exclude: true,
        }
    }

    pub fn include(mut self, patterns: Vec<String>) -> Self {
        self.include = patterns;
        self
    }

    pub fn exclude(mut self, patterns: Vec<String>) -> Self {
        self.exclude = patterns;
        self
    }

    pub fn validator<F>(mut self, f: F) -> Self
    where
        F: Fn(&str) -> bool + Send + Sync + 'static,
    {
        self.validator = Some(Arc::new(f));
        self
    }

    pub fn check_token_on_exclude(mut self, enabled: bool) -> Self {
        self.check_token_on_exclude = enabled;
        self
    }

    pub fn check(&self, path: &str) -> bool {
        let inc: Vec<&str> = self.include.iter().map(|s| s.as_str()).collect();
        let exc: Vec<&str> = self.exclude.iter().map(|s| s.as_str()).collect();
        need_auth(path, &inc, &exc)
    }

    pub fn validate_login_id(&self, login_id: &str) -> bool {
        self.validator.as_ref().is_none_or(|v| v(login_id))
    }
}

impl Default for PathAuthConfig {
    fn default() -> Self {
        Self::new()
    }
}

use crate::context::{BdTokenContext, RequestAuthMeta};
use crate::{BdTokenManager, TokenValue, token::TokenInfo};

#[derive(Debug, Clone)]
pub enum AuthFailureKind {
    MissingToken,

    InvalidToken,

    StorageUnavailable(String),
}

pub struct AuthResult {
    pub need_auth: bool,

    pub token: Option<TokenValue>,

    pub token_info: Option<TokenInfo>,

    pub is_valid: bool,

    pub failure: Option<AuthFailureKind>,
}

impl std::fmt::Debug for AuthResult {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str("AuthResult { .. }")
    }
}

impl AuthResult {
    pub fn should_reject(&self) -> bool {
        if !self.need_auth || self.is_valid {
            return false;
        }
        match &self.failure {
            Some(AuthFailureKind::StorageUnavailable(_)) => false,
            Some(AuthFailureKind::MissingToken | AuthFailureKind::InvalidToken) => true,
            None => true,
        }
    }

    pub fn should_service_unavailable(&self) -> bool {
        self.need_auth && matches!(self.failure, Some(AuthFailureKind::StorageUnavailable(_)))
    }

    pub fn login_id(&self) -> Option<&str> {
        self.token_info.as_ref().map(|t| t.login_id.as_ref())
    }
}

pub async fn process_auth(
    path: &str,
    token_str: Option<String>,
    config: &PathAuthConfig,
    manager: &BdTokenManager,
) -> AuthResult {
    let need_auth = config.check(path);
    let token = token_str.map(TokenValue::new);

    if !need_auth && !config.check_token_on_exclude {
        return AuthResult {
            need_auth,
            token,
            token_info: None,
            is_valid: false,
            failure: None,
        };
    }

    let (mut is_valid, token_info, mut failure) = match &token {
        None => (false, None, Some(AuthFailureKind::MissingToken)),
        Some(t) => match manager.load_and_touch(t).await {
            Ok(info) => (true, Some(info), None),
            Err(e) if e.is_storage_error() => (
                false,
                None,
                Some(AuthFailureKind::StorageUnavailable(e.to_string())),
            ),
            Err(_) => (false, None, Some(AuthFailureKind::InvalidToken)),
        },
    };

    if need_auth && is_valid {
        let ok = token_info
            .as_ref()
            .is_some_and(|info| config.validate_login_id(info.login_id.as_ref()));
        if !ok {
            is_valid = false;
            failure = Some(AuthFailureKind::InvalidToken);
        }
    }

    AuthResult {
        need_auth,
        token,
        token_info,
        is_valid,
        failure,
    }
}

pub fn create_context(result: &AuthResult, auth_meta: RequestAuthMeta) -> BdTokenContext {
    let mut builder = BdTokenContext::builder().auth_meta(auth_meta);
    if let (Some(token), Some(info)) = (&result.token, &result.token_info) {
        builder = builder
            .token(token.clone())
            .token_info(Arc::new(info.clone()))
            .login_id(info.login_id.as_ref());
    }
    builder.build()
}

pub fn extract_token<R: BdRequest>(req: &R, token_name: &str) -> Option<String> {
    let cfg = BdTokenConfig {
        token_name: token_name.to_string(),
        ..BdTokenConfig::default()
    };
    token_io::read_token(req, &cfg)
}

pub fn extract_token_from<R: BdRequest>(req: &R, config: &BdTokenConfig) -> Option<String> {
    token_io::read_token(req, config)
}

pub struct AuthFlowResult {
    pub auth: AuthResult,

    pub login_id: Option<String>,

    pub token: Option<TokenValue>,

    pub context: BdTokenContext,
}

impl std::fmt::Debug for AuthFlowResult {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str("AuthFlowResult { .. }")
    }
}

impl AuthFlowResult {
    pub fn should_reject(&self) -> bool {
        self.auth.should_reject()
    }

    pub fn should_service_unavailable(&self) -> bool {
        self.auth.should_service_unavailable()
    }

    pub async fn run<F, R>(self, fut: F) -> R
    where
        F: Future<Output = R>,
    {
        BdTokenContext::scope(self.context, fut).await
    }
}

pub async fn run_auth_flow<R: BdRequest>(
    req: &R,
    manager: &BdTokenManager,
    path_config: Option<&PathAuthConfig>,
) -> AuthFlowResult {
    let token_str = extract_token_from(req, &manager.config);
    let path = req.get_path();
    let auth_meta = RequestAuthMeta::from_request(req, manager.config.same_token_header.as_str());

    let (auth, ctx) = match path_config {
        Some(cfg) => {
            let auth = process_auth(path.as_str(), token_str.clone(), cfg, manager).await;
            let ctx = create_context(&auth, auth_meta);
            (auth, ctx)
        }
        None => {
            let token = token_str.map(TokenValue::new);
            let (is_valid, token_info, failure) = if let Some(ref t) = token {
                match manager.load_and_touch(t).await {
                    Ok(info) => (true, Some(info), None),
                    Err(e) if e.is_storage_error() => (
                        false,
                        None,
                        Some(AuthFailureKind::StorageUnavailable(e.to_string())),
                    ),
                    Err(_) => (false, None, Some(AuthFailureKind::InvalidToken)),
                }
            } else {
                (false, None, Some(AuthFailureKind::MissingToken))
            };
            let auth = AuthResult {
                need_auth: false,
                token: token.clone(),
                token_info,
                is_valid,
                failure,
            };
            let ctx = create_context(&auth, auth_meta);
            (auth, ctx)
        }
    };

    let login_id = auth.login_id().map(str::to_string);
    let token = auth.token.clone();
    AuthFlowResult {
        auth,
        login_id,
        token,
        context: ctx,
    }
}
