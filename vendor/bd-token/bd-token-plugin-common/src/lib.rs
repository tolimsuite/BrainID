#![allow(missing_docs, missing_debug_implementations)]

pub mod ext;
pub mod rejection;
pub mod snapshot;
pub mod state;

pub use ext::{BdLoginId, apply_to_typed_extensions};
pub use rejection::{
    BdTokenHttpStatus, CONTENT_TYPE_JSON, WWW_AUTHENTICATE, forbidden_json, forbidden_role_json,
    http_rejection_for, safe_required_json, service_unavailable_json, unauthorized_basic_json,
    unauthorized_json, write_json_body, www_authenticate_basic,
};
pub use snapshot::CapturedRequest;
pub use state::{BdTokenState, BdTokenStateBuilder};

pub use bd_token_adapter::{self, storage::BdStorage};
pub use bd_token_core::{self, prelude::*};
