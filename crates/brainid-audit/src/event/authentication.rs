use brainid_support::security::userdetails::UserType;

use crate::entity::{Actor, GeoLocation, UserAgent};

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum AuthenticationPrincipal {
    UserDetails {
        id: String,
        username: String,
        user_type: UserType,
    },
    Name(String),
}

impl AuthenticationPrincipal {
    pub fn id(&self) -> &str {
        match self {
            Self::UserDetails { id, .. } => id,
            Self::Name(name) => name,
        }
    }

    pub fn username(&self) -> &str {
        match self {
            Self::UserDetails { username, .. } => username,
            Self::Name(name) => name,
        }
    }

    pub fn user_type(&self) -> UserType {
        match self {
            Self::UserDetails { user_type, .. } => user_type.clone(),
            Self::Name(_) => UserType::user(),
        }
    }
}

#[derive(Debug, Clone, Default, PartialEq)]
pub struct AuthenticationDetails {
    pub authentication_provider_type: Option<String>,
    pub user_agent: Option<UserAgent>,
    pub geo_location: Option<GeoLocation>,
}

impl AuthenticationDetails {
    pub fn new(authentication_provider_type: Option<String>) -> Self {
        Self {
            authentication_provider_type,
            user_agent: None,
            geo_location: None,
        }
    }
}

#[derive(Debug, Clone, PartialEq)]
pub struct Authentication {
    pub principal: AuthenticationPrincipal,
    pub details: Option<AuthenticationDetails>,
}

impl Authentication {
    pub fn new(principal: AuthenticationPrincipal, details: Option<AuthenticationDetails>) -> Self {
        Self { principal, details }
    }

    pub fn user_details(
        id: impl Into<String>,
        username: impl Into<String>,
        user_type: UserType,
        details: Option<AuthenticationDetails>,
    ) -> Self {
        Self {
            principal: AuthenticationPrincipal::UserDetails {
                id: id.into(),
                username: username.into(),
                user_type,
            },
            details,
        }
    }

    pub fn name(name: impl Into<String>) -> Self {
        Self {
            principal: AuthenticationPrincipal::Name(name.into()),
            details: None,
        }
    }
}

pub fn actor_from_authentication(authentication: &Authentication) -> Actor {
    let auth_type = authentication
        .details
        .as_ref()
        .and_then(|details| details.authentication_provider_type.clone());
    Actor::new(
        authentication.principal.id(),
        authentication.principal.user_type(),
        auth_type,
    )
}
