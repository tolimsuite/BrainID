use brainid_support::exception::BrainIdException;

#[derive(Debug, thiserror::Error)]
pub enum CoreError {
    #[error("invalid setting value for {name}: {value}")]
    InvalidSetting { name: String, value: String },
    #[error("missing default setting for {name}")]
    MissingDefault { name: String },
    #[error("invalid {enum_name} value: {value}")]
    InvalidEnum {
        enum_name: &'static str,
        value: String,
    },
    #[error("invalid img-src host: {0}")]
    InvalidCspHost(String),
    #[error("content security policy has no img-src directive")]
    MissingImgSrcDirective,
    #[error(transparent)]
    BrainId(#[from] BrainIdException),
    #[error("{0}")]
    Dependency(Box<dyn std::error::Error + Send + Sync>),
    #[error("{0}")]
    Message(String),
}

impl CoreError {
    pub fn dependency<E>(error: E) -> Self
    where
        E: std::error::Error + Send + Sync + 'static,
    {
        Self::Dependency(Box::new(error))
    }

    pub fn into_brain_id_exception(self) -> BrainIdException {
        match self {
            Self::BrainId(exception) => exception,
            other => BrainIdException::new(other.to_string()),
        }
    }

    pub fn as_brain_id(&self) -> Option<&BrainIdException> {
        match self {
            Self::BrainId(exception) => Some(exception),
            _ => None,
        }
    }
}
