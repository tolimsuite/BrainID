use bd_token_core::router::AuthFlowResult;
use bd_token_core::token::TokenValue;

#[derive(Debug, Clone, PartialEq, Eq, Hash)]
pub struct BdLoginId(pub String);

impl BdLoginId {
    pub fn as_str(&self) -> &str {
        &self.0
    }

    pub fn into_inner(self) -> String {
        self.0
    }
}

impl From<String> for BdLoginId {
    fn from(s: String) -> Self {
        Self(s)
    }
}

impl std::fmt::Display for BdLoginId {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str(&self.0)
    }
}

pub fn apply_to_typed_extensions(extensions: &mut http::Extensions, flow: &AuthFlowResult) {
    if let Some(token) = &flow.token {
        extensions.insert(token.clone());
    }
    if let Some(login_id) = &flow.login_id {
        extensions.insert(BdLoginId(login_id.clone()));
    }
    extensions.insert(flow.context.clone());
}

pub fn apply_with_callbacks(
    flow: &AuthFlowResult,
    insert_token: impl FnOnce(TokenValue),
    insert_login_id: impl FnOnce(BdLoginId),
    insert_context: impl FnOnce(bd_token_core::BdTokenContext),
) {
    if let Some(token) = &flow.token {
        insert_token(token.clone());
    }
    if let Some(login_id) = &flow.login_id {
        insert_login_id(BdLoginId(login_id.clone()));
    }
    insert_context(flow.context.clone());
}
