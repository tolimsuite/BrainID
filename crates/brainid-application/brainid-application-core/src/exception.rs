use brainid_support::exception::{BrainIdException, DEFAULT_STATUS};
use brainid_support::i18n::Messages;

pub fn app_cert_not_exist_exception() -> BrainIdException {
    BrainIdException::new(Messages::get0("error.application.app.cert_not_found"))
}

pub fn app_config_not_exist_exception() -> BrainIdException {
    BrainIdException::detailed(
        "app_config_not_exist",
        Messages::get0("error.application.app.config_not_found"),
        DEFAULT_STATUS,
    )
}

pub fn app_not_config_exception() -> BrainIdException {
    BrainIdException::detailed(
        "app_not_config",
        Messages::get0("error.application.app.not_configured"),
        DEFAULT_STATUS,
    )
}

pub fn app_not_enable_exception() -> BrainIdException {
    BrainIdException::detailed(
        "app_not_enable",
        Messages::get0("error.application.app.not_enabled"),
        DEFAULT_STATUS,
    )
}

pub fn app_not_exist_exception() -> BrainIdException {
    BrainIdException::detailed(
        "app_not_exist",
        Messages::get0("error.application.app.not_found"),
        DEFAULT_STATUS,
    )
}

pub fn app_template_not_exist_exception() -> BrainIdException {
    BrainIdException::detailed(
        "app_template_not_exist",
        Messages::get0("error.application.app.template_not_found"),
        400,
    )
}

pub fn app_account_not_exist_exception() -> BrainIdException {
    BrainIdException::detailed(
        "app_account_not_exist",
        Messages::get0("error.communal.app.account_not_exist"),
        404,
    )
}

pub fn app_create_cert_exception() -> BrainIdException {
    BrainIdException::detailed(
        "app_create_cert_error",
        Messages::get0("error.communal.app.create_cert_failed"),
        DEFAULT_STATUS,
    )
}

#[cfg(test)]
mod tests {
    use brainid_support::i18n::{Locale, Messages};

    use super::*;

    #[test]
    fn exceptions_carry_the_legacy_error_codes_and_statuses() {
        let cases = [
            (
                app_not_exist_exception(),
                "app_not_exist",
                500,
                "error.application.app.not_found",
            ),
            (
                app_template_not_exist_exception(),
                "app_template_not_exist",
                400,
                "error.application.app.template_not_found",
            ),
            (
                app_config_not_exist_exception(),
                "app_config_not_exist",
                500,
                "error.application.app.config_not_found",
            ),
            (
                app_not_config_exception(),
                "app_not_config",
                500,
                "error.application.app.not_configured",
            ),
            (
                app_not_enable_exception(),
                "app_not_enable",
                500,
                "error.application.app.not_enabled",
            ),
            (
                app_account_not_exist_exception(),
                "app_account_not_exist",
                404,
                "error.communal.app.account_not_exist",
            ),
            (
                app_create_cert_exception(),
                "app_create_cert_error",
                500,
                "error.communal.app.create_cert_failed",
            ),
        ];
        for (exception, code, status, key) in cases {
            assert_eq!(exception.error_code(), code);
            assert_eq!(exception.http_status(), status);
            assert_eq!(
                exception.description(),
                Messages::get_locale(Locale::ZhCn, key, &[])
            );
        }
    }

    #[test]
    fn cert_missing_exception_uses_the_default_error_code() {
        let exception = app_cert_not_exist_exception();
        assert_eq!(exception.error_code(), "unknown_exception");
        assert_eq!(exception.http_status(), 500);
        assert_eq!(
            exception.description(),
            Messages::get_locale(Locale::ZhCn, "error.application.app.cert_not_found", &[])
        );
    }
}
