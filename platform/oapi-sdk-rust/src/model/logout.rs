/// Successful logout token processing outcome.
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum LogoutTokenOutcome {
    Ok { deleted_sessions: usize },
    Duplicate,
    TestChallenge { proof: String },
}

/// Outcome of processing a RabbitMQ logout message (including filtered messages).
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum LogoutOutcome {
    Ok { deleted_sessions: usize },
    Duplicate,
    TestChallenge { proof: String },
    Ignored { reason: String },
}

impl From<LogoutTokenOutcome> for LogoutOutcome {
    fn from(outcome: LogoutTokenOutcome) -> Self {
        match outcome {
            LogoutTokenOutcome::Ok { deleted_sessions } => {
                LogoutOutcome::Ok { deleted_sessions }
            }
            LogoutTokenOutcome::Duplicate => LogoutOutcome::Duplicate,
            LogoutTokenOutcome::TestChallenge { proof } => {
                LogoutOutcome::TestChallenge { proof }
            }
        }
    }
}

impl LogoutOutcome {
    /// Whether the message was processed (not filtered by clientId/appId).
    pub fn handled(&self) -> bool {
        !matches!(self, Self::Ignored { .. })
    }

    /// Filter reason when the message was ignored.
    pub fn ignored_reason(&self) -> Option<&str> {
        match self {
            Self::Ignored { reason } => Some(reason.as_str()),
            _ => None,
        }
    }

    pub fn deleted_sessions(&self) -> Option<usize> {
        match self {
            Self::Ok { deleted_sessions } => Some(*deleted_sessions),
            _ => None,
        }
    }

    pub fn is_duplicate(&self) -> bool {
        matches!(self, Self::Duplicate)
    }

    pub fn is_test_challenge(&self) -> bool {
        matches!(self, Self::TestChallenge { .. })
    }

    pub fn proof(&self) -> Option<&str> {
        match self {
            Self::TestChallenge { proof } => Some(proof.as_str()),
            _ => None,
        }
    }
}
