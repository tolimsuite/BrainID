use thiserror::Error;

#[derive(Debug, Clone, Error, PartialEq, Eq)]
pub enum CasError {
    #[error("CAS ticket time to live must not be null")]
    MissingTicketTimeToLive,
    #[error("CAS PGT time to live must not be null")]
    MissingPgtTimeToLive,
    #[error("CAS time to live is not a valid duration")]
    InvalidTimeToLive,
    #[error("CAS ticket store error: {0}")]
    Store(String),
    #[error("CAS ticket serialization error: {0}")]
    Serialization(String),
    #[error(
        "{}",
        brainid_support::i18n::Messages::get0("error.protocol.cas.context_unavailable")
    )]
    ContextUnavailable,
}
