#![allow(missing_docs, missing_debug_implementations)]

#[cfg(not(feature = "axum-08"))]
compile_error!(
    "bd-token-plugin-axum: enable feature `axum-08` (default). \
     Future Axum versions will be additional opt-in features."
);

pub mod shared;

pub use bd_token_plugin_common as common;
pub use bd_token_plugin_common::{BdLoginId, BdTokenState, BdTokenStateBuilder};
pub use shared::adapter::{AxumRequestAdapter, AxumRequestSnapshot, AxumResponseAdapter};

#[cfg(feature = "axum-08")]
mod v08;

#[cfg(feature = "axum-08")]
pub use v08::{
    BdCheckLoginLayer, BdCheckLoginMiddleware, BdCheckPermissionLayer, BdCheckPermissionMiddleware,
    BdTokenExtractor, BdTokenLayer, BdTokenMiddleware, LoginIdExtractor, OptionalBdTokenExtractor,
    bd_token_error_response,
};

pub use bd_token_adapter::{self, plugin::BdTokenPlugin, storage::BdStorage};
pub use bd_token_core::{self, prelude::*};
pub use bd_token_macro::*;

#[cfg(feature = "memory")]
pub use bd_token_storage_memory::MemoryStorage;

#[cfg(feature = "redis")]
pub use bd_token_storage_redis::RedisStorage;

#[cfg(feature = "database")]
pub use bd_token_storage_database::DatabaseStorage;
