use std::fmt;
use std::str::FromStr;

use brainid_communal::enums::EnumParseError;
use brainid_support::enums::BaseEnum;
use brainid_support::security::userdetails::UserType;
use serde::de::Error as _;
use serde::{Deserialize, Deserializer, Serialize, Serializer};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub struct Resource {
    code: &'static str,
    name: &'static str,
}

impl Resource {
    pub const fn new(code: &'static str, name: &'static str) -> Self {
        Self { code, name }
    }

    pub const fn code(self) -> &'static str {
        self.code
    }

    pub const fn name(self) -> &'static str {
        self.name
    }
}

impl fmt::Display for Resource {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        write!(formatter, "[{}]({})", self.name, self.code)
    }
}

pub struct MgtResource;

impl MgtResource {
    pub const ORG_ACCOUNT_RESOURCE: Resource = Resource::new(
        "brainid:event:resource:org_account",
        "Organization and users",
    );
    pub const USER_GROUP_RESOURCE: Resource =
        Resource::new("brainid:event:resource:user_group", "User group management");
    pub const POSITION_RESOURCE: Resource =
        Resource::new("brainid:event:resource:position", "Position management");
    pub const CUSTOM_FIELD_RESOURCE: Resource = Resource::new(
        "brainid:event:resource:custom_field",
        "Extension field management",
    );
    pub const IDENTITY_SOURCE_RESOURCE: Resource = Resource::new(
        "brainid:event:resource:identity_source",
        "Identity source management",
    );
    pub const AUTHENTICATION_RESOURCE: Resource = Resource::new(
        "brainid:event:resource:authentication",
        "Authentication management",
    );
    pub const IDP_RESOURCE: Resource =
        Resource::new("brainid:event:resource:idp", "Identity provider");
    pub const APP_RESOURCE: Resource = Resource::new(
        "brainid:event:resource:application",
        "Application management",
    );
    pub const SECURITY_RESOURCE: Resource =
        Resource::new("brainid:event:resource:security", "General security");
    pub const PASSWORD_POLICY_RESOURCE: Resource =
        Resource::new("brainid:event:resource:password_policy", "Password policy");
    pub const ADMINISTRATOR_RESOURCE: Resource = Resource::new(
        "brainid:event:resource:administrator",
        "System administrator",
    );
    pub const MESSAGE_RESOURCE: Resource =
        Resource::new("brainid:event:resource:message", "Message settings");
    pub const GEO_LOCATION_RESOURCE: Resource = Resource::new(
        "brainid:event:resource:geo_location",
        "IP geolocation database",
    );
    pub const STORAGE_RESOURCE: Resource =
        Resource::new("brainid:event:resource:storage", "Storage configuration");
    pub const SESSION_RESOURCE: Resource =
        Resource::new("brainid:event:resource:session", "Session management");
    pub const APP_GROUP_RESOURCE: Resource = Resource::new(
        "brainid:event:resource:app_group",
        "Application group management",
    );
    pub const SYSTEM_RESOURCE: Resource =
        Resource::new("brainid:event:resource:system", "System configuration");
}

pub struct UcResource;

impl UcResource {
    pub const MY_ACCOUNT_RESOURCE: Resource =
        Resource::new("brainid:event:resource:my_account", "My account");
    pub const MY_APP_RESOURCE: Resource =
        Resource::new("brainid:event:resource:my_app", "My applications");
    pub const SESSION_RESOURCE: Resource =
        Resource::new("brainid:event:resource:session", "Session management");
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum UserKind {
    User,
    Admin,
}

impl UserKind {
    pub const fn code(self) -> &'static str {
        match self {
            Self::User => "user",
            Self::Admin => "admin",
        }
    }

    pub fn user_type(self) -> UserType {
        match self {
            Self::User => UserType::user(),
            Self::Admin => UserType::admin(),
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct Type {
    code: &'static str,
    name: &'static str,
    resource: Resource,
    user_types: &'static [UserKind],
}

impl Type {
    pub const fn new(
        code: &'static str,
        name: &'static str,
        resource: Resource,
        user_types: &'static [UserKind],
    ) -> Self {
        Self {
            code,
            name,
            resource,
            user_types,
        }
    }

    pub const fn code(self) -> &'static str {
        self.code
    }

    pub const fn name(self) -> &'static str {
        self.name
    }

    pub const fn resource(self) -> Resource {
        self.resource
    }

    pub const fn user_types(self) -> &'static [UserKind] {
        self.user_types
    }
}

impl fmt::Display for Type {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        write!(
            formatter,
            "[{}]({}) {}",
            self.name, self.code, self.resource
        )
    }
}

pub struct AccountEventType;

impl AccountEventType {
    pub const CREATE_USER: Type = Type::new(
        "brainid:event:account:create_user",
        "Create user",
        MgtResource::ORG_ACCOUNT_RESOURCE,
        &[UserKind::Admin],
    );
    pub const UPDATE_USER: Type = Type::new(
        "brainid:event:account:update_user",
        "Update user",
        MgtResource::ORG_ACCOUNT_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DELETE_USER: Type = Type::new(
        "brainid:event:account:delete_user",
        "Delete user",
        MgtResource::ORG_ACCOUNT_RESOURCE,
        &[UserKind::Admin],
    );
    pub const MERGE_USER: Type = Type::new(
        "brainid:event:account:merge_user",
        "Merge user",
        MgtResource::ORG_ACCOUNT_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DISABLE_USER: Type = Type::new(
        "brainid:event:account:disabled_user",
        "Disable user",
        MgtResource::ORG_ACCOUNT_RESOURCE,
        &[UserKind::Admin],
    );
    pub const ENABLE_USER: Type = Type::new(
        "brainid:event:account:enabled_user",
        "Enable user",
        MgtResource::ORG_ACCOUNT_RESOURCE,
        &[UserKind::Admin],
    );
    pub const CREATE_ORG: Type = Type::new(
        "brainid:event:account:create_organization",
        "Create organization",
        MgtResource::ORG_ACCOUNT_RESOURCE,
        &[UserKind::Admin],
    );
    pub const UPDATE_ORG: Type = Type::new(
        "brainid:event:account:update_organization",
        "Update organization",
        MgtResource::ORG_ACCOUNT_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DELETE_ORGANIZATION: Type = Type::new(
        "brainid:event:account:delete_organization",
        "Delete organization",
        MgtResource::ORG_ACCOUNT_RESOURCE,
        &[UserKind::Admin],
    );
    pub const MOVE_ORGANIZATION: Type = Type::new(
        "brainid:event:account:move_organization",
        "Move organization",
        MgtResource::ORG_ACCOUNT_RESOURCE,
        &[UserKind::Admin],
    );
    pub const CREATE_ORGANIZATION_MEMBER: Type = Type::new(
        "brainid:event:account:create_organization_member",
        "Add organization user",
        MgtResource::ORG_ACCOUNT_RESOURCE,
        &[UserKind::Admin],
    );
    pub const USER_RESIGN: Type = Type::new(
        "brainid:event:account:user_resign",
        "Offboard user",
        MgtResource::ORG_ACCOUNT_RESOURCE,
        &[UserKind::Admin],
    );
    pub const MODIFY_USER_EMAIL: Type = Type::new(
        "brainid:event:account:update_email",
        "Change email",
        MgtResource::ORG_ACCOUNT_RESOURCE,
        &[UserKind::Admin],
    );
    pub const MODIFY_USER_PHONE: Type = Type::new(
        "brainid:event:account:update_phone",
        "Change phone",
        MgtResource::ORG_ACCOUNT_RESOURCE,
        &[UserKind::Admin],
    );
    pub const MODIFY_USER_PASSWORD: Type = Type::new(
        "brainid:event:account:update_password",
        "Change password",
        MgtResource::ORG_ACCOUNT_RESOURCE,
        &[UserKind::Admin],
    );
    pub const UNLOCK_USER: Type = Type::new(
        "brainid:event:account:unlock_user",
        "Unlock user",
        MgtResource::ORG_ACCOUNT_RESOURCE,
        &[UserKind::Admin],
    );
    pub const CREATE_USER_GROUP: Type = Type::new(
        "brainid:event:account:create_user_group",
        "Create static user group",
        MgtResource::USER_GROUP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const UPDATE_USER_GROUP: Type = Type::new(
        "brainid:event:account:update_user_group",
        "Update static user group",
        MgtResource::USER_GROUP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DELETE_USER_GROUP: Type = Type::new(
        "brainid:event:account:delete_user_group",
        "Delete static user group",
        MgtResource::USER_GROUP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const ADD_USER_GROUP_MEMBER: Type = Type::new(
        "brainid:event:account:add_user_group_member",
        "Add static user group member",
        MgtResource::USER_GROUP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const REMOVE_USER_GROUP_MEMBER: Type = Type::new(
        "brainid:event:account:remove_user_group_member",
        "Remove static user group member",
        MgtResource::USER_GROUP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const CREATE_USER_DYNAMIC_GROUP: Type = Type::new(
        "brainid:event:account:create_user_dynamic_group",
        "Create dynamic user group",
        MgtResource::USER_GROUP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const UPDATE_USER_DYNAMIC_GROUP: Type = Type::new(
        "brainid:event:account:update_user_dynamic_group",
        "Update dynamic user group",
        MgtResource::USER_GROUP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const UPDATE_USER_DYNAMIC_GROUP_FILTER_RULE: Type = Type::new(
        "brainid:event:account:update_user_dynamic_group:filter_rule",
        "Edit dynamic user group filter rule",
        MgtResource::USER_GROUP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DELETE_USER_DYNAMIC_GROUP: Type = Type::new(
        "brainid:event:account:delete_user_dynamic_group",
        "Delete dynamic user group",
        MgtResource::USER_GROUP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const CREATE_POSITION: Type = Type::new(
        "brainid:event:account:create_position",
        "Create position",
        MgtResource::POSITION_RESOURCE,
        &[UserKind::Admin],
    );
    pub const UPDATE_POSITION: Type = Type::new(
        "brainid:event:account:update_position",
        "Update position",
        MgtResource::POSITION_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DELETE_POSITION: Type = Type::new(
        "brainid:event:account:delete_position",
        "Delete position",
        MgtResource::POSITION_RESOURCE,
        &[UserKind::Admin],
    );
    pub const ENABLE_POSITION: Type = Type::new(
        "brainid:event:account:enable_position",
        "Enable position",
        MgtResource::POSITION_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DISABLE_POSITION: Type = Type::new(
        "brainid:event:account:disable_position",
        "Disable position",
        MgtResource::POSITION_RESOURCE,
        &[UserKind::Admin],
    );
    pub const ADD_POSITION_MEMBER: Type = Type::new(
        "brainid:event:account:add_position_member",
        "Add position member",
        MgtResource::POSITION_RESOURCE,
        &[UserKind::Admin],
    );
    pub const REMOVE_POSITION_MEMBER: Type = Type::new(
        "brainid:event:account:remove_position_member",
        "Remove position member",
        MgtResource::POSITION_RESOURCE,
        &[UserKind::Admin],
    );
    pub const CREATE_CUSTOM_FIELD: Type = Type::new(
        "brainid:event:account:create_custom_field",
        "Create extension field",
        MgtResource::CUSTOM_FIELD_RESOURCE,
        &[UserKind::Admin],
    );
    pub const UPDATE_CUSTOM_FIELD: Type = Type::new(
        "brainid:event:account:update_custom_field",
        "Update extension field",
        MgtResource::CUSTOM_FIELD_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DELETE_CUSTOM_FIELD: Type = Type::new(
        "brainid:event:account:delete_custom_field",
        "Delete extension field",
        MgtResource::CUSTOM_FIELD_RESOURCE,
        &[UserKind::Admin],
    );
    pub const ENABLE_CUSTOM_FIELD: Type = Type::new(
        "brainid:event:account:enable_custom_field",
        "Enable extension field",
        MgtResource::CUSTOM_FIELD_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DISABLE_CUSTOM_FIELD: Type = Type::new(
        "brainid:event:account:disable_custom_field",
        "Disable extension field",
        MgtResource::CUSTOM_FIELD_RESOURCE,
        &[UserKind::Admin],
    );
    pub const CREATE_IDENTITY_RESOURCE: Type = Type::new(
        "brainid:event:account:create_identity_resource",
        "Create identity source",
        MgtResource::IDENTITY_SOURCE_RESOURCE,
        &[UserKind::Admin],
    );
    pub const UPDATE_IDENTITY_RESOURCE: Type = Type::new(
        "brainid:event:account:update_identity_resource",
        "Update identity source",
        MgtResource::IDENTITY_SOURCE_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DELETE_IDENTITY_RESOURCE: Type = Type::new(
        "brainid:event:account:delete_identity_resource",
        "Delete identity source",
        MgtResource::IDENTITY_SOURCE_RESOURCE,
        &[UserKind::Admin],
    );
    pub const ENABLE_IDENTITY_RESOURCE: Type = Type::new(
        "brainid:event:account:enable_identity_resource",
        "Enable identity source",
        MgtResource::IDENTITY_SOURCE_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DISABLE_IDENTITY_RESOURCE: Type = Type::new(
        "brainid:event:account:disable_identity_resource",
        "Disable identity source",
        MgtResource::IDENTITY_SOURCE_RESOURCE,
        &[UserKind::Admin],
    );
    pub const IDENTITY_RESOURCE_SYNC: Type = Type::new(
        "brainid:event:account:identity_resource_sync",
        "Identity source synchronization",
        MgtResource::IDENTITY_SOURCE_RESOURCE,
        &[UserKind::Admin],
    );
}

pub struct AppEventType;

impl AppEventType {
    pub const ADD_APP: Type = Type::new(
        "brainid:event:app:create",
        "Add application",
        MgtResource::APP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const ENABLE_APP: Type = Type::new(
        "brainid:event:app:enabled",
        "Enable application",
        MgtResource::APP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DISABLE_APP: Type = Type::new(
        "brainid:event:app:disabled",
        "Disable application",
        MgtResource::APP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const UPDATE_APP: Type = Type::new(
        "brainid:event:app:update",
        "Update application",
        MgtResource::APP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const SAVE_APP_CONFIG: Type = Type::new(
        "brainid:event:app:save:config",
        "Save application configuration",
        MgtResource::APP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DELETE_APP: Type = Type::new(
        "brainid:event:app:delete",
        "Delete application",
        MgtResource::APP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const APP_ACCESS_POLICY: Type = Type::new(
        "brainid:event:app:access_policy",
        "Add application access authorization",
        MgtResource::APP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const ENABLE_APP_ACCESS_POLICY: Type = Type::new(
        "brainid:event:app:enable_access_policy",
        "Enable application access authorization",
        MgtResource::APP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DISABLE_APP_ACCESS_POLICY: Type = Type::new(
        "brainid:event:app:disable_access_policy",
        "Disable application access authorization",
        MgtResource::APP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const APP_CANCEL_ACCESS_POLICY: Type = Type::new(
        "brainid:event:app:cancel_access_policy",
        "Revoke application access authorization",
        MgtResource::APP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const APPROVE_APP_ACCESS_REQUEST: Type = Type::new(
        "brainid:event:app:approve_access_request",
        "Approve application access request",
        MgtResource::APP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const REJECT_APP_ACCESS_REQUEST: Type = Type::new(
        "brainid:event:app:reject_access_request",
        "Reject application access request",
        MgtResource::APP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const ADD_APP_ACCOUNT: Type = Type::new(
        "brainid:event:app:add_app_account",
        "Add application account",
        MgtResource::APP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const UPDATE_DEFAULT_APP_ACCOUNT: Type = Type::new(
        "brainid:event:app:update_default_app_account",
        "Update default application account",
        MgtResource::APP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DELETE_APP_ACCOUNT: Type = Type::new(
        "brainid:event:app:delete_app_account",
        "Delete application account",
        MgtResource::APP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const SAVE_SSO_CONFIG: Type = Type::new(
        "brainid:event:app:save_sso_config",
        "Save SSO configuration",
        MgtResource::APP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const SAVE_APP_PERMISSION_RESOURCE: Type = Type::new(
        "brainid:event:app:save_app_permission_resource",
        "Save application permission resource",
        MgtResource::APP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const UPDATE_APP_PERMISSION_RESOURCE: Type = Type::new(
        "brainid:event:app:update_app_permission_resource",
        "Update application permission resource",
        MgtResource::APP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DELETE_APP_PERMISSION_RESOURCE: Type = Type::new(
        "brainid:event:app:delete_app_permission_resource",
        "Delete application permission resource",
        MgtResource::APP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const ENABLE_APP_PERMISSION_RESOURCE: Type = Type::new(
        "brainid:event:app:enable_app_permission_resource",
        "Enable application permission resource",
        MgtResource::APP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DISABLE_APP_PERMISSION_RESOURCE: Type = Type::new(
        "brainid:event:app:disable_app_permission_resource",
        "Disable application permission resource",
        MgtResource::APP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DELETE_USER_IDP_BIND: Type = Type::new(
        "brainid:event:app:delete_user_idp_bind",
        "Remove user identity provider binding",
        MgtResource::APP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const SAVE_APP_PERMISSION_ROLE: Type = Type::new(
        "brainid:event:app:save_app_permission_role",
        "Add application role",
        MgtResource::APP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const UPDATE_APP_PERMISSION_ROLE: Type = Type::new(
        "brainid:event:app:update_app_permission_role",
        "Update application role",
        MgtResource::APP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DELETE_APP_PERMISSION_ROLE: Type = Type::new(
        "brainid:event:app:delete_app_permission_role",
        "Delete application role",
        MgtResource::APP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const ADD_APP_GROUP: Type = Type::new(
        "brainid:event:app_group:create",
        "Add application group",
        MgtResource::APP_GROUP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const UPDATE_APP_GROUP: Type = Type::new(
        "brainid:event:app_group:update",
        "Update application group",
        MgtResource::APP_GROUP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DELETE_APP_GROUP: Type = Type::new(
        "brainid:event:app_group:delete",
        "Delete application group",
        MgtResource::APP_GROUP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const REMOVE_APP_GROUP_ASSOCIATION: Type = Type::new(
        "brainid:event:remove_app_group_association",
        "Remove application group association",
        MgtResource::APP_GROUP_RESOURCE,
        &[UserKind::Admin],
    );
}

pub struct AuthenticationEventType;

impl AuthenticationEventType {
    pub const ADD_IDP: Type = Type::new(
        "brainid:event:idp_add",
        "Add identity provider",
        MgtResource::IDP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const UPDATE_IDP: Type = Type::new(
        "brainid:event:idp_update",
        "Update identity provider",
        MgtResource::IDP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const ENABLE_IDP: Type = Type::new(
        "brainid:event:idp_enabled",
        "Enable identity provider",
        MgtResource::IDP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DISABLE_IDP: Type = Type::new(
        "brainid:event:idp_disabled",
        "Disable identity provider",
        MgtResource::IDP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DELETE_IDP: Type = Type::new(
        "brainid:event:idp_delete",
        "Delete identity provider",
        MgtResource::IDP_RESOURCE,
        &[UserKind::Admin],
    );
    pub const LOGIN_MGT: Type = Type::new(
        "brainid:event:login:mgt",
        "Sign in to Admin Console",
        MgtResource::AUTHENTICATION_RESOURCE,
        &[UserKind::Admin],
    );
    pub const LOGOUT_MGT: Type = Type::new(
        "brainid:event:logout:mgt",
        "Sign out of Admin Console",
        MgtResource::AUTHENTICATION_RESOURCE,
        &[UserKind::Admin],
    );
    pub const SAVE_MFA_CONFIGURATION: Type = Type::new(
        "brainid:event:save_mfa_configuration",
        "Save MFA configuration",
        MgtResource::AUTHENTICATION_RESOURCE,
        &[UserKind::Admin],
    );
    pub const CREATE_AUTHENTICATION_POLICY: Type = Type::new(
        "brainid:event:create_authentication_policy",
        "Create authentication policy",
        MgtResource::AUTHENTICATION_RESOURCE,
        &[UserKind::Admin],
    );
    pub const UPDATE_AUTHENTICATION_POLICY: Type = Type::new(
        "brainid:event:update_authentication_policy",
        "Update authentication policy",
        MgtResource::AUTHENTICATION_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DELETE_AUTHENTICATION_POLICY: Type = Type::new(
        "brainid:event:delete_authentication_policy",
        "Delete authentication policy",
        MgtResource::AUTHENTICATION_RESOURCE,
        &[UserKind::Admin],
    );
    pub const ENABLE_AUTHENTICATION_POLICY: Type = Type::new(
        "brainid:event:enable_authentication_policy",
        "Enable authentication policy",
        MgtResource::AUTHENTICATION_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DISABLE_AUTHENTICATION_POLICY: Type = Type::new(
        "brainid:event:disable_authentication_policy",
        "Disable authentication policy",
        MgtResource::AUTHENTICATION_RESOURCE,
        &[UserKind::Admin],
    );
}

pub struct MonitorEventType;

impl MonitorEventType {
    pub const DOWN_LINE_SESSION: Type = Type::new(
        "brainid:event:monitor:down_line_session",
        "Terminate session",
        MgtResource::SESSION_RESOURCE,
        &[UserKind::Admin],
    );
}

pub struct SettingEventType;

impl SettingEventType {
    pub const SAVE_LOGIN_SECURITY_BASIC_SETTINGS: Type = Type::new(
        "brainid:event:setting:save_security_basic",
        "Save security basics",
        MgtResource::SECURITY_RESOURCE,
        &[UserKind::Admin],
    );
    pub const SAVE_PASSWORD_POLICY: Type = Type::new(
        "brainid:event:setting:save_password_policy",
        "Save password policy",
        MgtResource::PASSWORD_POLICY_RESOURCE,
        &[UserKind::Admin],
    );
    pub const UPDATE_PASSWORD_POLICY: Type = Type::new(
        "brainid:event:setting:update_password_policy",
        "Update password policy",
        MgtResource::PASSWORD_POLICY_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DELETE_PASSWORD_POLICY: Type = Type::new(
        "brainid:event:setting:delete_password_policy",
        "Delete password policy",
        MgtResource::PASSWORD_POLICY_RESOURCE,
        &[UserKind::Admin],
    );
    pub const ENABLE_PASSWORD_POLICY: Type = Type::new(
        "brainid:event:setting:enable_password_policy",
        "Enable password policy",
        MgtResource::PASSWORD_POLICY_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DISABLE_PASSWORD_POLICY: Type = Type::new(
        "brainid:event:setting:disable_password_policy",
        "Disable password policy",
        MgtResource::PASSWORD_POLICY_RESOURCE,
        &[UserKind::Admin],
    );
    pub const SORT_PASSWORD_POLICY: Type = Type::new(
        "brainid:event:setting:sort_password_policy",
        "Update password policy priority",
        MgtResource::PASSWORD_POLICY_RESOURCE,
        &[UserKind::Admin],
    );
    pub const SAVE_SECURITY_POLICY_SETTINGS: Type = Type::new(
        "brainid:event:setting:save_security_policy",
        "Save security defense policy",
        MgtResource::SECURITY_RESOURCE,
        &[UserKind::Admin],
    );
    pub const ADD_ADMINISTRATOR_ROLE: Type = Type::new(
        "brainid:event:setting:add_administrator_role",
        "Add role",
        MgtResource::ADMINISTRATOR_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DELETE_ADMINISTRATOR_ROLE: Type = Type::new(
        "brainid:event:setting:delete_administrator_role",
        "Delete role",
        MgtResource::ADMINISTRATOR_RESOURCE,
        &[UserKind::Admin],
    );
    pub const UPDATE_ADMINISTRATOR_ROLE: Type = Type::new(
        "brainid:event:setting:update_administrator_role",
        "Update role",
        MgtResource::ADMINISTRATOR_RESOURCE,
        &[UserKind::Admin],
    );
    pub const ENABLE_ADMINISTRATOR_ROLE: Type = Type::new(
        "brainid:event:setting:enable_administrator_role",
        "Enable role",
        MgtResource::ADMINISTRATOR_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DISABLE_ADMINISTRATOR_ROLE: Type = Type::new(
        "brainid:event:setting:disable_administrator_role",
        "Disable role",
        MgtResource::ADMINISTRATOR_RESOURCE,
        &[UserKind::Admin],
    );
    pub const ASSIGN_ADMINISTRATOR_ROLES: Type = Type::new(
        "brainid:event:setting:assign_administrator_roles",
        "Assign administrator roles",
        MgtResource::ADMINISTRATOR_RESOURCE,
        &[UserKind::Admin],
    );
    pub const ADD_ADMINISTRATOR: Type = Type::new(
        "brainid:event:setting:add_administrator",
        "Add administrator",
        MgtResource::ADMINISTRATOR_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DELETE_ADMINISTRATOR: Type = Type::new(
        "brainid:event:setting:delete_administrator",
        "Delete administrator",
        MgtResource::ADMINISTRATOR_RESOURCE,
        &[UserKind::Admin],
    );
    pub const UPDATE_ADMINISTRATOR: Type = Type::new(
        "brainid:event:setting:update_administrator",
        "Update administrator",
        MgtResource::ADMINISTRATOR_RESOURCE,
        &[UserKind::Admin],
    );
    pub const ENABLE_ADMINISTRATOR: Type = Type::new(
        "brainid:event:setting:enable_administrator",
        "Enable administrator",
        MgtResource::ADMINISTRATOR_RESOURCE,
        &[UserKind::Admin],
    );
    pub const DISABLE_ADMINISTRATOR: Type = Type::new(
        "brainid:event:setting:disable_administrator",
        "Disable administrator",
        MgtResource::ADMINISTRATOR_RESOURCE,
        &[UserKind::Admin],
    );
    pub const RESET_ADMINISTRATOR_PASSWORD: Type = Type::new(
        "brainid:event:setting:reset_administrator_password",
        "Reset administrator password",
        MgtResource::ADMINISTRATOR_RESOURCE,
        &[UserKind::Admin],
    );
    pub const SAVE_MAIL_TEMPLATE: Type = Type::new(
        "brainid:event:setting:save_mail_template",
        "Save mail template",
        MgtResource::MESSAGE_RESOURCE,
        &[UserKind::Admin],
    );
    pub const OFF_MAIL_SERVICE: Type = Type::new(
        "brainid:event:setting:off_mail_service",
        "Disable mail service",
        MgtResource::MESSAGE_RESOURCE,
        &[UserKind::Admin],
    );
    pub const SAVE_MAIL_SERVICE: Type = Type::new(
        "brainid:event:setting:save_mail_service",
        "Save mail service",
        MgtResource::MESSAGE_RESOURCE,
        &[UserKind::Admin],
    );
    pub const OFF_SMS_SERVICE: Type = Type::new(
        "brainid:event:setting:off_sms_verify_service",
        "Disable SMS verification service",
        MgtResource::MESSAGE_RESOURCE,
        &[UserKind::Admin],
    );
    pub const SAVE_SMS_SERVICE: Type = Type::new(
        "brainid:event:setting:save_sms_verify_service",
        "Save SMS verification service",
        MgtResource::MESSAGE_RESOURCE,
        &[UserKind::Admin],
    );
    pub const OFF_STORAGE_SERVICE: Type = Type::new(
        "brainid:event:setting:off_storage_service",
        "Disable storage service",
        MgtResource::STORAGE_RESOURCE,
        &[UserKind::Admin],
    );
    pub const SAVE_STORAGE_SERVICE: Type = Type::new(
        "brainid:event:setting:save_storage_service",
        "Save storage service",
        MgtResource::STORAGE_RESOURCE,
        &[UserKind::Admin],
    );
    pub const UPDATE_SYSTEM_NAME: Type = Type::new(
        "brainid:event:setting:update_system_name",
        "Update system name",
        MgtResource::SYSTEM_RESOURCE,
        &[UserKind::Admin],
    );
    pub const UPLOAD_SYSTEM_ICON: Type = Type::new(
        "brainid:event:setting:upload_system_icon",
        "Upload system icon",
        MgtResource::SYSTEM_RESOURCE,
        &[UserKind::Admin],
    );
    pub const RESTORE_SYSTEM_DEFAULTS: Type = Type::new(
        "brainid:event:setting:restore_system_defaults",
        "Restore system defaults",
        MgtResource::SYSTEM_RESOURCE,
        &[UserKind::Admin],
    );
    pub const UPDATE_SYSTEM_UI_CONFIG: Type = Type::new(
        "brainid:event:setting:update_system_ui_config",
        "Update system UI configuration",
        MgtResource::SYSTEM_RESOURCE,
        &[UserKind::Admin],
    );
    pub const RESTORE_SYSTEM_UI_CONFIG: Type = Type::new(
        "brainid:event:setting:restore_system_ui_config",
        "Restore system UI configuration",
        MgtResource::SYSTEM_RESOURCE,
        &[UserKind::Admin],
    );
    pub const OFF_GEO_LOCATION_SERVICE: Type = Type::new(
        "brainid:event:setting:off_geoip_service",
        "Disable geolocation service",
        MgtResource::GEO_LOCATION_RESOURCE,
        &[UserKind::Admin],
    );
    pub const SAVE_GEO_LOCATION_SERVICE: Type = Type::new(
        "brainid:event:setting:save_geoip_service",
        "Save geolocation service",
        MgtResource::GEO_LOCATION_RESOURCE,
        &[UserKind::Admin],
    );
}

pub struct UcEventType;

impl UcEventType {
    pub const APP_SSO: Type = Type::new(
        "brainid:event:app:sso",
        "Single sign-on",
        UcResource::MY_APP_RESOURCE,
        &[UserKind::User],
    );
    pub const APP_SLO: Type = Type::new(
        "brainid:event:app:login",
        "Single sign-out",
        UcResource::MY_APP_RESOURCE,
        &[UserKind::User],
    );
    pub const APPLY_APP_ACCESS_REQUEST: Type = Type::new(
        "brainid:event:app:apply_access_request",
        "Apply for application access",
        UcResource::MY_APP_RESOURCE,
        &[UserKind::User],
    );
    pub const CANCEL_APP_ACCESS_REQUEST: Type = Type::new(
        "brainid:event:app:cancel_access_request",
        "Cancel application access request",
        UcResource::MY_APP_RESOURCE,
        &[UserKind::User],
    );
    pub const BIND_IDP_USER: Type = Type::new(
        "brainid:event:account:bind_idp_user",
        "Bind identity provider",
        UcResource::MY_ACCOUNT_RESOURCE,
        &[UserKind::User],
    );
    pub const UNBIND_IDP_USER: Type = Type::new(
        "brainid:event:account:unbind_idp_user",
        "Unbind identity provider",
        UcResource::MY_ACCOUNT_RESOURCE,
        &[UserKind::User],
    );
    pub const MODIFY_ACCOUNT_INFO: Type = Type::new(
        "brainid:event:account:update_account_info",
        "Update account",
        UcResource::MY_ACCOUNT_RESOURCE,
        &[UserKind::User],
    );
    pub const MODIFY_USER_EMAIL: Type = Type::new(
        "brainid:event:account:update_email",
        "Change email",
        UcResource::MY_ACCOUNT_RESOURCE,
        &[UserKind::User],
    );
    pub const MODIFY_USER_PHONE: Type = Type::new(
        "brainid:event:account:update_phone",
        "Change phone",
        UcResource::MY_ACCOUNT_RESOURCE,
        &[UserKind::User],
    );
    pub const MODIFY_USER_PASSWORD: Type = Type::new(
        "brainid:event:account:update_password",
        "Change password",
        UcResource::MY_ACCOUNT_RESOURCE,
        &[UserKind::User],
    );
    pub const BIND_MFA: Type = Type::new(
        "brainid:event:account:bind_maf",
        "Bind MFA",
        UcResource::MY_ACCOUNT_RESOURCE,
        &[UserKind::User],
    );
    pub const PREPARE_MODIFY_PASSWORD: Type = Type::new(
        "brainid:event:account:prepare_modify_password",
        "Prepare password change",
        UcResource::MY_ACCOUNT_RESOURCE,
        &[UserKind::User],
    );
    pub const PREPARE_MODIFY_PHONE: Type = Type::new(
        "brainid:event:account:prepare_modify_phone",
        "Prepare phone change",
        UcResource::MY_ACCOUNT_RESOURCE,
        &[UserKind::User],
    );
    pub const PREPARE_MODIFY_EMAIL: Type = Type::new(
        "brainid:event:account:prepare_modify_email",
        "Prepare email change",
        UcResource::MY_ACCOUNT_RESOURCE,
        &[UserKind::User],
    );
    pub const PREPARE_BIND_MFA: Type = Type::new(
        "brainid:event:account:prepare_bind_mfa",
        "Prepare MFA binding",
        UcResource::MY_ACCOUNT_RESOURCE,
        &[UserKind::User],
    );
    pub const UNBIND_MFA: Type = Type::new(
        "brainid:event:account:unbind_maf",
        "Unbind MFA",
        UcResource::MY_ACCOUNT_RESOURCE,
        &[UserKind::User],
    );
    pub const LOGIN_UC: Type = Type::new(
        "brainid:event:login:uc",
        "Sign in to User Center",
        MgtResource::AUTHENTICATION_RESOURCE,
        &[UserKind::User],
    );
    pub const LOGOUT_UC: Type = Type::new(
        "brainid:event:logout:uc",
        "Sign out of User Center",
        MgtResource::AUTHENTICATION_RESOURCE,
        &[UserKind::User],
    );
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum EventType {
    LoginUc,
    LoginMgt,
    LogoutUcUc,
    LogoutMgt,
    SaveMfaConfiguration,
    CreateAuthenticationPolicy,
    UpdateAuthenticationPolicy,
    DeleteAuthenticationPolicy,
    EnableAuthenticationPolicy,
    DisableAuthenticationPolicy,
    CreateOrg,
    UpdateOrg,
    DeleteOrg,
    MoveOrganization,
    CreateOrganizationMember,
    CreateUser,
    UpdateUser,
    DeleteUser,
    MergeUser,
    EnableUser,
    DisableUser,
    UserResign,
    ModifyUserPhone,
    ModifyUserPassword,
    UnlockUser,
    ModifyAccountInfoUc,
    ModifyUserPasswordUc,
    ModifyUserPhoneUc,
    ModifyUserEmailUc,
    BindMfa,
    UnbindMfa,
    BindIdpUser,
    UnbindIdpUser,
    PrepareModifyPassword,
    PrepareModifyPhone,
    PrepareModifyEmail,
    PrepareBindMfa,
    CreateUserGroup,
    UpdateUserGroup,
    DeleteUserGroup,
    AddUserGroupMember,
    RemoveUserGroupMember,
    CreateUserDynamicGroup,
    UpdateUserDynamicGroup,
    DeleteUserDynamicGroup,
    UpdateUserDynamicGroupFilterRule,
    CreatePosition,
    UpdatePosition,
    DeletePosition,
    EnablePosition,
    DisablePosition,
    AddPositionMember,
    RemovePositionMember,
    CreateCustomField,
    UpdateCustomField,
    DeleteCustomField,
    EnableCustomField,
    DisableCustomField,
    CreateIdentityResource,
    UpdateIdentityResource,
    DeleteIdentityResource,
    EnableIdentityResource,
    DisableIdentityResource,
    IdentityResourceSync,
    AddIdp,
    UpdateIdp,
    DeleteIdp,
    EnableIdp,
    DisableIdp,
    AppSso,
    AppSlo,
    ApplyAppAccessRequest,
    CancelAppAccessRequest,
    AddApp,
    EnableApp,
    DisableApp,
    UpdateApp,
    SaveAppConfig,
    DeleteApp,
    AppAuthorization,
    EnableAppAccessPolicy,
    DisableAppAccessPolicy,
    AppCancelAccessPolicy,
    ApproveAppAccessRequest,
    RejectAppAccessRequest,
    AddAppAccount,
    UpdateDefaultAppAccount,
    DeleteAppAccount,
    SaveSsoConfig,
    SaveAppPermissionResource,
    UpdateAppPermissionResource,
    DeleteAppPermissionResource,
    EnableAppPermissionResource,
    DisableAppPermissionResource,
    DeleteUserIdpBind,
    SaveAppPermissionRole,
    UpdateAppPermissionRole,
    DeleteAppPermissionRole,
    SaveLoginSecurityBasicSettings,
    SaveSecurityPolicySettings,
    SavePasswordPolicy,
    UpdatePasswordPolicy,
    DeletePasswordPolicy,
    EnablePasswordPolicy,
    DisablePasswordPolicy,
    SortPasswordPolicy,
    AddAdministrator,
    UpdateAdministrator,
    DeleteAdministrator,
    EnableAdministrator,
    DisableAdministrator,
    ResetAdministratorPassword,
    AddAdministratorRole,
    UpdateAdministratorRole,
    DeleteAdministratorRole,
    EnableAdministratorRole,
    DisableAdministratorRole,
    AssignAdministratorRoles,
    SaveMailTemplate,
    SaveMailService,
    OffMailService,
    SaveSmsService,
    OffSmsService,
    SaveGeoLocationService,
    OffGeoLocationService,
    SaveStorageService,
    OffStorageService,
    UpdateSystemName,
    UploadSystemIcon,
    RestoreSystemDefaults,
    UpdateSystemUiConfig,
    RestoreSystemUiConfig,
    DownLineSession,
    AddAppGroup,
    UpdateAppGroup,
    DeleteAppGroup,
    RemoveAppGroupAssociation,
}

impl EventType {
    pub const ALL: &'static [EventType] = &[
        EventType::LoginUc,
        EventType::LoginMgt,
        EventType::LogoutUcUc,
        EventType::LogoutMgt,
        EventType::SaveMfaConfiguration,
        EventType::CreateAuthenticationPolicy,
        EventType::UpdateAuthenticationPolicy,
        EventType::DeleteAuthenticationPolicy,
        EventType::EnableAuthenticationPolicy,
        EventType::DisableAuthenticationPolicy,
        EventType::CreateOrg,
        EventType::UpdateOrg,
        EventType::DeleteOrg,
        EventType::MoveOrganization,
        EventType::CreateOrganizationMember,
        EventType::CreateUser,
        EventType::UpdateUser,
        EventType::DeleteUser,
        EventType::MergeUser,
        EventType::EnableUser,
        EventType::DisableUser,
        EventType::UserResign,
        EventType::ModifyUserPhone,
        EventType::ModifyUserPassword,
        EventType::UnlockUser,
        EventType::ModifyAccountInfoUc,
        EventType::ModifyUserPasswordUc,
        EventType::ModifyUserPhoneUc,
        EventType::ModifyUserEmailUc,
        EventType::BindMfa,
        EventType::UnbindMfa,
        EventType::BindIdpUser,
        EventType::UnbindIdpUser,
        EventType::PrepareModifyPassword,
        EventType::PrepareModifyPhone,
        EventType::PrepareModifyEmail,
        EventType::PrepareBindMfa,
        EventType::CreateUserGroup,
        EventType::UpdateUserGroup,
        EventType::DeleteUserGroup,
        EventType::AddUserGroupMember,
        EventType::RemoveUserGroupMember,
        EventType::CreateUserDynamicGroup,
        EventType::UpdateUserDynamicGroup,
        EventType::DeleteUserDynamicGroup,
        EventType::UpdateUserDynamicGroupFilterRule,
        EventType::CreatePosition,
        EventType::UpdatePosition,
        EventType::DeletePosition,
        EventType::EnablePosition,
        EventType::DisablePosition,
        EventType::AddPositionMember,
        EventType::RemovePositionMember,
        EventType::CreateCustomField,
        EventType::UpdateCustomField,
        EventType::DeleteCustomField,
        EventType::EnableCustomField,
        EventType::DisableCustomField,
        EventType::CreateIdentityResource,
        EventType::UpdateIdentityResource,
        EventType::DeleteIdentityResource,
        EventType::EnableIdentityResource,
        EventType::DisableIdentityResource,
        EventType::IdentityResourceSync,
        EventType::AddIdp,
        EventType::UpdateIdp,
        EventType::DeleteIdp,
        EventType::EnableIdp,
        EventType::DisableIdp,
        EventType::AppSso,
        EventType::AppSlo,
        EventType::ApplyAppAccessRequest,
        EventType::CancelAppAccessRequest,
        EventType::AddApp,
        EventType::EnableApp,
        EventType::DisableApp,
        EventType::UpdateApp,
        EventType::SaveAppConfig,
        EventType::DeleteApp,
        EventType::AppAuthorization,
        EventType::EnableAppAccessPolicy,
        EventType::DisableAppAccessPolicy,
        EventType::AppCancelAccessPolicy,
        EventType::ApproveAppAccessRequest,
        EventType::RejectAppAccessRequest,
        EventType::AddAppAccount,
        EventType::UpdateDefaultAppAccount,
        EventType::DeleteAppAccount,
        EventType::SaveSsoConfig,
        EventType::SaveAppPermissionResource,
        EventType::UpdateAppPermissionResource,
        EventType::DeleteAppPermissionResource,
        EventType::EnableAppPermissionResource,
        EventType::DisableAppPermissionResource,
        EventType::DeleteUserIdpBind,
        EventType::SaveAppPermissionRole,
        EventType::UpdateAppPermissionRole,
        EventType::DeleteAppPermissionRole,
        EventType::SaveLoginSecurityBasicSettings,
        EventType::SaveSecurityPolicySettings,
        EventType::SavePasswordPolicy,
        EventType::UpdatePasswordPolicy,
        EventType::DeletePasswordPolicy,
        EventType::EnablePasswordPolicy,
        EventType::DisablePasswordPolicy,
        EventType::SortPasswordPolicy,
        EventType::AddAdministrator,
        EventType::UpdateAdministrator,
        EventType::DeleteAdministrator,
        EventType::EnableAdministrator,
        EventType::DisableAdministrator,
        EventType::ResetAdministratorPassword,
        EventType::AddAdministratorRole,
        EventType::UpdateAdministratorRole,
        EventType::DeleteAdministratorRole,
        EventType::EnableAdministratorRole,
        EventType::DisableAdministratorRole,
        EventType::AssignAdministratorRoles,
        EventType::SaveMailTemplate,
        EventType::SaveMailService,
        EventType::OffMailService,
        EventType::SaveSmsService,
        EventType::OffSmsService,
        EventType::SaveGeoLocationService,
        EventType::OffGeoLocationService,
        EventType::SaveStorageService,
        EventType::OffStorageService,
        EventType::UpdateSystemName,
        EventType::UploadSystemIcon,
        EventType::RestoreSystemDefaults,
        EventType::UpdateSystemUiConfig,
        EventType::RestoreSystemUiConfig,
        EventType::DownLineSession,
        EventType::AddAppGroup,
        EventType::UpdateAppGroup,
        EventType::DeleteAppGroup,
        EventType::RemoveAppGroupAssociation,
    ];

    pub const fn definition(self) -> Type {
        match self {
            EventType::LoginUc => UcEventType::LOGIN_UC,
            EventType::LoginMgt => AuthenticationEventType::LOGIN_MGT,
            EventType::LogoutUcUc => UcEventType::LOGOUT_UC,
            EventType::LogoutMgt => AuthenticationEventType::LOGOUT_MGT,
            EventType::SaveMfaConfiguration => AuthenticationEventType::SAVE_MFA_CONFIGURATION,
            EventType::CreateAuthenticationPolicy => {
                AuthenticationEventType::CREATE_AUTHENTICATION_POLICY
            }
            EventType::UpdateAuthenticationPolicy => {
                AuthenticationEventType::UPDATE_AUTHENTICATION_POLICY
            }
            EventType::DeleteAuthenticationPolicy => {
                AuthenticationEventType::DELETE_AUTHENTICATION_POLICY
            }
            EventType::EnableAuthenticationPolicy => {
                AuthenticationEventType::ENABLE_AUTHENTICATION_POLICY
            }
            EventType::DisableAuthenticationPolicy => {
                AuthenticationEventType::DISABLE_AUTHENTICATION_POLICY
            }
            EventType::CreateOrg => AccountEventType::CREATE_ORG,
            EventType::UpdateOrg => AccountEventType::UPDATE_ORG,
            EventType::DeleteOrg => AccountEventType::DELETE_ORGANIZATION,
            EventType::MoveOrganization => AccountEventType::MOVE_ORGANIZATION,
            EventType::CreateOrganizationMember => AccountEventType::CREATE_ORGANIZATION_MEMBER,
            EventType::CreateUser => AccountEventType::CREATE_USER,
            EventType::UpdateUser => AccountEventType::UPDATE_USER,
            EventType::DeleteUser => AccountEventType::DELETE_USER,
            EventType::MergeUser => AccountEventType::MERGE_USER,
            EventType::EnableUser => AccountEventType::ENABLE_USER,
            EventType::DisableUser => AccountEventType::DISABLE_USER,
            EventType::UserResign => AccountEventType::USER_RESIGN,
            EventType::ModifyUserPhone => AccountEventType::MODIFY_USER_PHONE,
            EventType::ModifyUserPassword => AccountEventType::MODIFY_USER_PASSWORD,
            EventType::UnlockUser => AccountEventType::UNLOCK_USER,
            EventType::ModifyAccountInfoUc => UcEventType::MODIFY_ACCOUNT_INFO,
            EventType::ModifyUserPasswordUc => UcEventType::MODIFY_USER_PASSWORD,
            EventType::ModifyUserPhoneUc => UcEventType::MODIFY_USER_PHONE,
            EventType::ModifyUserEmailUc => UcEventType::MODIFY_USER_EMAIL,
            EventType::BindMfa => UcEventType::BIND_MFA,
            EventType::UnbindMfa => UcEventType::UNBIND_MFA,
            EventType::BindIdpUser => UcEventType::BIND_IDP_USER,
            EventType::UnbindIdpUser => UcEventType::UNBIND_IDP_USER,
            EventType::PrepareModifyPassword => UcEventType::PREPARE_MODIFY_PASSWORD,
            EventType::PrepareModifyPhone => UcEventType::PREPARE_MODIFY_PHONE,
            EventType::PrepareModifyEmail => UcEventType::PREPARE_MODIFY_EMAIL,
            EventType::PrepareBindMfa => UcEventType::PREPARE_BIND_MFA,
            EventType::CreateUserGroup => AccountEventType::CREATE_USER_GROUP,
            EventType::UpdateUserGroup => AccountEventType::UPDATE_USER_GROUP,
            EventType::DeleteUserGroup => AccountEventType::DELETE_USER_GROUP,
            EventType::AddUserGroupMember => AccountEventType::ADD_USER_GROUP_MEMBER,
            EventType::RemoveUserGroupMember => AccountEventType::REMOVE_USER_GROUP_MEMBER,
            EventType::CreateUserDynamicGroup => AccountEventType::CREATE_USER_DYNAMIC_GROUP,
            EventType::UpdateUserDynamicGroup => AccountEventType::UPDATE_USER_DYNAMIC_GROUP,
            EventType::DeleteUserDynamicGroup => AccountEventType::DELETE_USER_DYNAMIC_GROUP,
            EventType::UpdateUserDynamicGroupFilterRule => {
                AccountEventType::UPDATE_USER_DYNAMIC_GROUP_FILTER_RULE
            }
            EventType::CreatePosition => AccountEventType::CREATE_POSITION,
            EventType::UpdatePosition => AccountEventType::UPDATE_POSITION,
            EventType::DeletePosition => AccountEventType::DELETE_POSITION,
            EventType::EnablePosition => AccountEventType::ENABLE_POSITION,
            EventType::DisablePosition => AccountEventType::DISABLE_POSITION,
            EventType::AddPositionMember => AccountEventType::ADD_POSITION_MEMBER,
            EventType::RemovePositionMember => AccountEventType::REMOVE_POSITION_MEMBER,
            EventType::CreateCustomField => AccountEventType::CREATE_CUSTOM_FIELD,
            EventType::UpdateCustomField => AccountEventType::UPDATE_CUSTOM_FIELD,
            EventType::DeleteCustomField => AccountEventType::DELETE_CUSTOM_FIELD,
            EventType::EnableCustomField => AccountEventType::ENABLE_CUSTOM_FIELD,
            EventType::DisableCustomField => AccountEventType::DISABLE_CUSTOM_FIELD,
            EventType::CreateIdentityResource => AccountEventType::CREATE_IDENTITY_RESOURCE,
            EventType::UpdateIdentityResource => AccountEventType::UPDATE_IDENTITY_RESOURCE,
            EventType::DeleteIdentityResource => AccountEventType::DELETE_IDENTITY_RESOURCE,
            EventType::EnableIdentityResource => AccountEventType::ENABLE_IDENTITY_RESOURCE,
            EventType::DisableIdentityResource => AccountEventType::DISABLE_IDENTITY_RESOURCE,
            EventType::IdentityResourceSync => AccountEventType::IDENTITY_RESOURCE_SYNC,
            EventType::AddIdp => AuthenticationEventType::ADD_IDP,
            EventType::UpdateIdp => AuthenticationEventType::UPDATE_IDP,
            EventType::DeleteIdp => AuthenticationEventType::DELETE_IDP,
            EventType::EnableIdp => AuthenticationEventType::ENABLE_IDP,
            EventType::DisableIdp => AuthenticationEventType::DISABLE_IDP,
            EventType::AppSso => UcEventType::APP_SSO,
            EventType::AppSlo => UcEventType::APP_SLO,
            EventType::ApplyAppAccessRequest => UcEventType::APPLY_APP_ACCESS_REQUEST,
            EventType::CancelAppAccessRequest => UcEventType::CANCEL_APP_ACCESS_REQUEST,
            EventType::AddApp => AppEventType::ADD_APP,
            EventType::EnableApp => AppEventType::ENABLE_APP,
            EventType::DisableApp => AppEventType::DISABLE_APP,
            EventType::UpdateApp => AppEventType::UPDATE_APP,
            EventType::SaveAppConfig => AppEventType::SAVE_APP_CONFIG,
            EventType::DeleteApp => AppEventType::DELETE_APP,
            EventType::AppAuthorization => AppEventType::APP_ACCESS_POLICY,
            EventType::EnableAppAccessPolicy => AppEventType::ENABLE_APP_ACCESS_POLICY,
            EventType::DisableAppAccessPolicy => AppEventType::DISABLE_APP_ACCESS_POLICY,
            EventType::AppCancelAccessPolicy => AppEventType::APP_CANCEL_ACCESS_POLICY,
            EventType::ApproveAppAccessRequest => AppEventType::APPROVE_APP_ACCESS_REQUEST,
            EventType::RejectAppAccessRequest => AppEventType::REJECT_APP_ACCESS_REQUEST,
            EventType::AddAppAccount => AppEventType::ADD_APP_ACCOUNT,
            EventType::UpdateDefaultAppAccount => AppEventType::UPDATE_DEFAULT_APP_ACCOUNT,
            EventType::DeleteAppAccount => AppEventType::DELETE_APP_ACCOUNT,
            EventType::SaveSsoConfig => AppEventType::SAVE_SSO_CONFIG,
            EventType::SaveAppPermissionResource => AppEventType::SAVE_APP_PERMISSION_RESOURCE,
            EventType::UpdateAppPermissionResource => AppEventType::UPDATE_APP_PERMISSION_RESOURCE,
            EventType::DeleteAppPermissionResource => AppEventType::DELETE_APP_PERMISSION_RESOURCE,
            EventType::EnableAppPermissionResource => AppEventType::ENABLE_APP_PERMISSION_RESOURCE,
            EventType::DisableAppPermissionResource => {
                AppEventType::DISABLE_APP_PERMISSION_RESOURCE
            }
            EventType::DeleteUserIdpBind => AppEventType::DELETE_USER_IDP_BIND,
            EventType::SaveAppPermissionRole => AppEventType::SAVE_APP_PERMISSION_ROLE,
            EventType::UpdateAppPermissionRole => AppEventType::UPDATE_APP_PERMISSION_ROLE,
            EventType::DeleteAppPermissionRole => AppEventType::DELETE_APP_PERMISSION_ROLE,
            EventType::SaveLoginSecurityBasicSettings => {
                SettingEventType::SAVE_LOGIN_SECURITY_BASIC_SETTINGS
            }
            EventType::SaveSecurityPolicySettings => {
                SettingEventType::SAVE_SECURITY_POLICY_SETTINGS
            }
            EventType::SavePasswordPolicy => SettingEventType::SAVE_PASSWORD_POLICY,
            EventType::UpdatePasswordPolicy => SettingEventType::UPDATE_PASSWORD_POLICY,
            EventType::DeletePasswordPolicy => SettingEventType::DELETE_PASSWORD_POLICY,
            EventType::EnablePasswordPolicy => SettingEventType::ENABLE_PASSWORD_POLICY,
            EventType::DisablePasswordPolicy => SettingEventType::DISABLE_PASSWORD_POLICY,
            EventType::SortPasswordPolicy => SettingEventType::SORT_PASSWORD_POLICY,
            EventType::AddAdministrator => SettingEventType::ADD_ADMINISTRATOR,
            EventType::UpdateAdministrator => SettingEventType::UPDATE_ADMINISTRATOR,
            EventType::DeleteAdministrator => SettingEventType::DELETE_ADMINISTRATOR,
            EventType::EnableAdministrator => SettingEventType::ENABLE_ADMINISTRATOR,
            EventType::DisableAdministrator => SettingEventType::DISABLE_ADMINISTRATOR,
            EventType::ResetAdministratorPassword => SettingEventType::RESET_ADMINISTRATOR_PASSWORD,
            EventType::AddAdministratorRole => SettingEventType::ADD_ADMINISTRATOR_ROLE,
            EventType::UpdateAdministratorRole => SettingEventType::UPDATE_ADMINISTRATOR_ROLE,
            EventType::DeleteAdministratorRole => SettingEventType::DELETE_ADMINISTRATOR_ROLE,
            EventType::EnableAdministratorRole => SettingEventType::ENABLE_ADMINISTRATOR_ROLE,
            EventType::DisableAdministratorRole => SettingEventType::DISABLE_ADMINISTRATOR_ROLE,
            EventType::AssignAdministratorRoles => SettingEventType::ASSIGN_ADMINISTRATOR_ROLES,
            EventType::SaveMailTemplate => SettingEventType::SAVE_MAIL_TEMPLATE,
            EventType::SaveMailService => SettingEventType::SAVE_MAIL_SERVICE,
            EventType::OffMailService => SettingEventType::OFF_MAIL_SERVICE,
            EventType::SaveSmsService => SettingEventType::SAVE_SMS_SERVICE,
            EventType::OffSmsService => SettingEventType::OFF_SMS_SERVICE,
            EventType::SaveGeoLocationService => SettingEventType::SAVE_GEO_LOCATION_SERVICE,
            EventType::OffGeoLocationService => SettingEventType::OFF_GEO_LOCATION_SERVICE,
            EventType::SaveStorageService => SettingEventType::SAVE_STORAGE_SERVICE,
            EventType::OffStorageService => SettingEventType::OFF_STORAGE_SERVICE,
            EventType::UpdateSystemName => SettingEventType::UPDATE_SYSTEM_NAME,
            EventType::UploadSystemIcon => SettingEventType::UPLOAD_SYSTEM_ICON,
            EventType::RestoreSystemDefaults => SettingEventType::RESTORE_SYSTEM_DEFAULTS,
            EventType::UpdateSystemUiConfig => SettingEventType::UPDATE_SYSTEM_UI_CONFIG,
            EventType::RestoreSystemUiConfig => SettingEventType::RESTORE_SYSTEM_UI_CONFIG,
            EventType::DownLineSession => MonitorEventType::DOWN_LINE_SESSION,
            EventType::AddAppGroup => AppEventType::ADD_APP_GROUP,
            EventType::UpdateAppGroup => AppEventType::UPDATE_APP_GROUP,
            EventType::DeleteAppGroup => AppEventType::DELETE_APP_GROUP,
            EventType::RemoveAppGroupAssociation => AppEventType::REMOVE_APP_GROUP_ASSOCIATION,
        }
    }

    pub const fn code_str(self) -> &'static str {
        self.definition().code()
    }

    pub const fn name(self) -> &'static str {
        self.definition().name()
    }

    pub const fn resource(self) -> Resource {
        self.definition().resource()
    }

    pub const fn user_types(self) -> &'static [UserKind] {
        self.definition().user_types()
    }

    pub fn from_code(code: &str) -> Option<EventType> {
        Self::ALL.iter().copied().find(|event_type| {
            event_type.code_str() == code || event_type.legacy_codes().contains(&code)
        })
    }

    pub const fn legacy_codes(self) -> &'static [&'static str] {
        match self {
            EventType::LoginUc => &["brainid:event:login:portal"],
            EventType::LogoutUcUc => &["brainid:event:logout:portal"],
            _ => &[],
        }
    }
}

impl BaseEnum for EventType {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        self.name().to_string()
    }
}

impl fmt::Display for EventType {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        formatter.write_str(self.code_str())
    }
}

impl FromStr for EventType {
    type Err = EnumParseError;

    fn from_str(value: &str) -> Result<Self, Self::Err> {
        Self::from_code(value).ok_or_else(|| EnumParseError::new("EventType", value))
    }
}

impl Serialize for EventType {
    fn serialize<S: Serializer>(&self, serializer: S) -> Result<S::Ok, S::Error> {
        serializer.serialize_str(self.code_str())
    }
}

impl<'de> Deserialize<'de> for EventType {
    fn deserialize<D: Deserializer<'de>>(deserializer: D) -> Result<Self, D::Error> {
        let code = String::deserialize(deserializer)?;
        Self::from_code(&code)
            .ok_or_else(|| D::Error::custom(EnumParseError::new("EventType", &code)))
    }
}

#[cfg(test)]
mod tests {
    use super::EventType;

    #[test]
    fn access_request_event_types_use_expected_codes_resources_and_user_kinds() {
        use super::{EventType, MgtResource, UcResource, UserKind};

        let cases = [
            (
                EventType::ApplyAppAccessRequest,
                "brainid:event:app:apply_access_request",
                UcResource::MY_APP_RESOURCE,
                &[UserKind::User][..],
            ),
            (
                EventType::CancelAppAccessRequest,
                "brainid:event:app:cancel_access_request",
                UcResource::MY_APP_RESOURCE,
                &[UserKind::User][..],
            ),
            (
                EventType::ApproveAppAccessRequest,
                "brainid:event:app:approve_access_request",
                MgtResource::APP_RESOURCE,
                &[UserKind::Admin][..],
            ),
            (
                EventType::RejectAppAccessRequest,
                "brainid:event:app:reject_access_request",
                MgtResource::APP_RESOURCE,
                &[UserKind::Admin][..],
            ),
        ];
        for (event_type, code, resource, user_kinds) in cases {
            assert!(EventType::ALL.contains(&event_type));
            assert_eq!(event_type.code_str(), code);
            assert_eq!(event_type.resource(), resource);
            assert_eq!(event_type.user_types(), user_kinds);
            assert_eq!(EventType::from_code(code), Some(event_type));
        }
    }

    #[test]
    fn reads_legacy_portal_event_codes_as_uc() {
        assert_eq!(
            EventType::from_code("brainid:event:login:portal"),
            Some(EventType::LoginUc)
        );
        assert_eq!(
            EventType::from_code("brainid:event:logout:portal"),
            Some(EventType::LogoutUcUc)
        );
        assert_eq!(
            serde_json::from_str::<EventType>("\"brainid:event:login:portal\"").unwrap(),
            EventType::LoginUc
        );
        assert_eq!(EventType::LoginUc.code_str(), "brainid:event:login:uc");
        assert_eq!(
            EventType::LoginUc.legacy_codes(),
            &["brainid:event:login:portal"]
        );
        assert!(EventType::LoginMgt.legacy_codes().is_empty());
    }
}
