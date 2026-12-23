use brainid_support::exception::{BrainIdException, DEFAULT_STATUS};
use brainid_support::i18n::Messages;

pub fn api_call_exception(message: impl Into<String>) -> BrainIdException {
    BrainIdException::new(message)
}

pub fn invalid_client_config_exception(message: impl Into<String>) -> BrainIdException {
    BrainIdException::new(message)
}

pub fn identity_source_not_configured_exception() -> BrainIdException {
    BrainIdException::detailed(
        "identity_source_not_configured",
        Messages::get0("error.identity_source.not_configured"),
        400,
    )
}

pub fn identity_source_not_exist_exception() -> BrainIdException {
    BrainIdException::detailed(
        "identity_source_not_exist",
        Messages::get0("error.identity_source.not_found"),
        DEFAULT_STATUS,
    )
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn builds_not_configured_exception() {
        let exception = identity_source_not_configured_exception();
        assert_eq!(exception.error_code(), "identity_source_not_configured");
        assert_eq!(exception.http_status(), 400);
        assert_eq!(
            exception.description(),
            Messages::get0("error.identity_source.not_configured")
        );
    }

    #[test]
    fn builds_not_exist_and_api_call_exceptions() {
        let exception = identity_source_not_exist_exception();
        assert_eq!(exception.error_code(), "identity_source_not_exist");
        assert_eq!(exception.http_status(), 500);
        let api_call = api_call_exception("upstream failed");
        assert_eq!(api_call.description(), "upstream failed");
        let invalid = invalid_client_config_exception("bad config");
        assert_eq!(invalid.description(), "bad config");
    }
}
