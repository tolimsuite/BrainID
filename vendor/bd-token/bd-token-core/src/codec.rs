use bd_token_adapter::serializer::SharedSerializer;
use serde::{Serialize, de::DeserializeOwned};

use crate::error::{BdTokenError, BdTokenResult};

#[inline]
pub fn encode_value<T: Serialize + ?Sized>(
    serializer: &SharedSerializer,
    value: &T,
) -> BdTokenResult<String> {
    serializer.encode(value).map_err(BdTokenError::from)
}

#[inline]
pub fn decode_value<T: DeserializeOwned>(
    serializer: &SharedSerializer,
    raw: &str,
) -> BdTokenResult<T> {
    serializer.decode(raw).map_err(BdTokenError::from)
}
