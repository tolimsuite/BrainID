use std::collections::BTreeSet;

use serde::{Deserialize, Serialize};
use sqlx::{PgPool, Row};

pub const ADMIN_PERMISSION_WILDCARD: &str = "*";
pub const SUPER_ADMIN_ROLE_ID: &str = "builtin-super-admin";
pub const SUPER_ADMIN_ROLE_CODE: &str = "super_admin";

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct AdminPermissionGroupDefinition {
    pub code: &'static str,
    pub name_key: &'static str,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct AdminPermissionDefinition {
    pub code: &'static str,
    pub group: &'static str,
    pub name_key: &'static str,
}

pub const ADMIN_PERMISSION_GROUPS: &[AdminPermissionGroupDefinition] = &[
    AdminPermissionGroupDefinition {
        code: "dashboard",
        name_key: "display.admin.permission.group.dashboard",
    },
    AdminPermissionGroupDefinition {
        code: "account",
        name_key: "display.admin.permission.group.account",
    },
    AdminPermissionGroupDefinition {
        code: "app",
        name_key: "display.admin.permission.group.app",
    },
    AdminPermissionGroupDefinition {
        code: "audit",
        name_key: "display.admin.permission.group.audit",
    },
    AdminPermissionGroupDefinition {
        code: "authn",
        name_key: "display.admin.permission.group.authn",
    },
    AdminPermissionGroupDefinition {
        code: "session",
        name_key: "display.admin.permission.group.session",
    },
    AdminPermissionGroupDefinition {
        code: "security",
        name_key: "display.admin.permission.group.security",
    },
    AdminPermissionGroupDefinition {
        code: "setting",
        name_key: "display.admin.permission.group.setting",
    },
];

pub const ADMIN_PERMISSIONS: &[AdminPermissionDefinition] = &[
    AdminPermissionDefinition {
        code: "dashboard:view",
        group: "dashboard",
        name_key: "display.admin.permission.dashboard.view",
    },
    AdminPermissionDefinition {
        code: "account:user:view",
        group: "account",
        name_key: "display.admin.permission.account.user.view",
    },
    AdminPermissionDefinition {
        code: "account:user:manage",
        group: "account",
        name_key: "display.admin.permission.account.user.manage",
    },
    AdminPermissionDefinition {
        code: "account:user_group:view",
        group: "account",
        name_key: "display.admin.permission.account.user_group.view",
    },
    AdminPermissionDefinition {
        code: "account:user_group:manage",
        group: "account",
        name_key: "display.admin.permission.account.user_group.manage",
    },
    AdminPermissionDefinition {
        code: "account:identity_source:view",
        group: "account",
        name_key: "display.admin.permission.account.identity_source.view",
    },
    AdminPermissionDefinition {
        code: "account:identity_source:manage",
        group: "account",
        name_key: "display.admin.permission.account.identity_source.manage",
    },
    AdminPermissionDefinition {
        code: "account:position:view",
        group: "account",
        name_key: "display.admin.permission.account.position.view",
    },
    AdminPermissionDefinition {
        code: "account:position:manage",
        group: "account",
        name_key: "display.admin.permission.account.position.manage",
    },
    AdminPermissionDefinition {
        code: "account:custom_field:view",
        group: "account",
        name_key: "display.admin.permission.account.custom_field.view",
    },
    AdminPermissionDefinition {
        code: "account:custom_field:manage",
        group: "account",
        name_key: "display.admin.permission.account.custom_field.manage",
    },
    AdminPermissionDefinition {
        code: "app:view",
        group: "app",
        name_key: "display.admin.permission.app.view",
    },
    AdminPermissionDefinition {
        code: "app:manage",
        group: "app",
        name_key: "display.admin.permission.app.manage",
    },
    AdminPermissionDefinition {
        code: "app:access_request:view",
        group: "app",
        name_key: "display.admin.permission.app.access_request.view",
    },
    AdminPermissionDefinition {
        code: "app:access_request:manage",
        group: "app",
        name_key: "display.admin.permission.app.access_request.manage",
    },
    AdminPermissionDefinition {
        code: "audit:view",
        group: "audit",
        name_key: "display.admin.permission.audit.view",
    },
    AdminPermissionDefinition {
        code: "authn:view",
        group: "authn",
        name_key: "display.admin.permission.authn.view",
    },
    AdminPermissionDefinition {
        code: "authn:manage",
        group: "authn",
        name_key: "display.admin.permission.authn.manage",
    },
    AdminPermissionDefinition {
        code: "session:view",
        group: "session",
        name_key: "display.admin.permission.session.view",
    },
    AdminPermissionDefinition {
        code: "session:manage",
        group: "session",
        name_key: "display.admin.permission.session.manage",
    },
    AdminPermissionDefinition {
        code: "security:setting:view",
        group: "security",
        name_key: "display.admin.permission.security.setting.view",
    },
    AdminPermissionDefinition {
        code: "security:setting:manage",
        group: "security",
        name_key: "display.admin.permission.security.setting.manage",
    },
    AdminPermissionDefinition {
        code: "security:password_policy:view",
        group: "security",
        name_key: "display.admin.permission.security.password_policy.view",
    },
    AdminPermissionDefinition {
        code: "security:password_policy:manage",
        group: "security",
        name_key: "display.admin.permission.security.password_policy.manage",
    },
    AdminPermissionDefinition {
        code: "security:administrator:view",
        group: "security",
        name_key: "display.admin.permission.security.administrator.view",
    },
    AdminPermissionDefinition {
        code: "security:administrator:manage",
        group: "security",
        name_key: "display.admin.permission.security.administrator.manage",
    },
    AdminPermissionDefinition {
        code: "setting:view",
        group: "setting",
        name_key: "display.admin.permission.setting.view",
    },
    AdminPermissionDefinition {
        code: "setting:manage",
        group: "setting",
        name_key: "display.admin.permission.setting.manage",
    },
];

pub fn permission_definition(code: &str) -> Option<&'static AdminPermissionDefinition> {
    ADMIN_PERMISSIONS
        .iter()
        .find(|definition| definition.code == code)
}

pub fn is_known_permission(code: &str) -> bool {
    permission_definition(code).is_some()
}

pub fn permission_name_key(code: &str) -> Option<&'static str> {
    permission_definition(code).map(|definition| definition.name_key)
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AdminRoleGrant {
    pub id: String,
    pub name: String,
    pub code: String,
    pub permissions: Vec<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct AdminAuthorization {
    pub roles: Vec<AdminRoleGrant>,
    pub permissions: Vec<String>,
}

impl AdminAuthorization {
    pub fn from_roles(roles: Vec<AdminRoleGrant>) -> Self {
        let mut permissions = BTreeSet::new();
        for role in &roles {
            for permission in &role.permissions {
                permissions.insert(permission.clone());
            }
        }
        Self {
            roles,
            permissions: permissions.into_iter().collect(),
        }
    }

    pub fn has_permission(&self, permission: &str) -> bool {
        self.permissions
            .iter()
            .any(|granted| granted == ADMIN_PERMISSION_WILDCARD || granted == permission)
    }

    pub fn is_super_admin(&self) -> bool {
        self.has_permission(ADMIN_PERMISSION_WILDCARD)
    }
}

const ADMIN_AUTHORIZATION_SQL: &str = r#"
SELECT r.id_, r.name_, r.code_, p.permission_code
FROM brainid_admin_user_roles ur
INNER JOIN brainid_admin_roles r ON r.id_ = ur.role_id
LEFT JOIN brainid_admin_role_permissions p ON p.role_id = r.id_
WHERE ur.user_id = $1
  AND r.is_enabled = TRUE
  AND (r.is_deleted IS NULL OR r.is_deleted = FALSE)
ORDER BY r.id_, p.permission_code
"#;

pub async fn load_admin_authorization(
    pool: &PgPool,
    user_id: &str,
) -> Result<AdminAuthorization, sqlx::Error> {
    let rows = sqlx::query(ADMIN_AUTHORIZATION_SQL)
        .bind(user_id)
        .fetch_all(pool)
        .await?;
    let mut roles: Vec<AdminRoleGrant> = Vec::new();
    for row in rows {
        let id: String = row.try_get("id_")?;
        let name: String = row.try_get("name_")?;
        let code: String = row.try_get("code_")?;
        let permission_code: Option<String> = row.try_get("permission_code")?;
        if roles.last().is_some_and(|role| role.id == id) {
            let role = roles.last_mut().expect("checked existing role");
            if let Some(permission_code) = permission_code {
                role.permissions.push(permission_code);
            }
        } else {
            let permissions = permission_code.into_iter().collect();
            roles.push(AdminRoleGrant {
                id,
                name,
                code,
                permissions,
            });
        }
    }
    Ok(AdminAuthorization::from_roles(roles))
}

#[cfg(test)]
mod tests {
    use super::*;
    use brainid_support::i18n::{Locale, Messages};

    #[test]
    fn catalog_covers_every_console_permission_once() {
        let codes: Vec<&str> = ADMIN_PERMISSIONS
            .iter()
            .map(|definition| definition.code)
            .collect();
        let unique: BTreeSet<&str> = codes.iter().copied().collect();
        assert_eq!(codes.len(), unique.len());
        for expected in [
            "dashboard:view",
            "account:user:view",
            "account:user:manage",
            "account:user_group:view",
            "account:user_group:manage",
            "account:identity_source:view",
            "account:identity_source:manage",
            "account:position:view",
            "account:position:manage",
            "account:custom_field:view",
            "account:custom_field:manage",
            "app:view",
            "app:manage",
            "app:access_request:view",
            "app:access_request:manage",
            "audit:view",
            "authn:view",
            "authn:manage",
            "session:view",
            "session:manage",
            "security:setting:view",
            "security:setting:manage",
            "security:password_policy:view",
            "security:password_policy:manage",
            "security:administrator:view",
            "security:administrator:manage",
            "setting:view",
            "setting:manage",
        ] {
            assert!(is_known_permission(expected), "{expected}");
        }
        assert_eq!(ADMIN_PERMISSIONS.len(), 28);
        for definition in ADMIN_PERMISSIONS {
            assert!(
                ADMIN_PERMISSION_GROUPS
                    .iter()
                    .any(|group| group.code == definition.group),
                "{}",
                definition.code
            );
            assert_eq!(
                permission_name_key(definition.code),
                Some(definition.name_key)
            );
        }
    }

    #[test]
    fn catalog_labels_are_localized_in_both_languages() {
        for definition in ADMIN_PERMISSIONS {
            for locale in [Locale::ZhCn, Locale::EnUs] {
                let label = Messages::get_locale(locale, definition.name_key, &[]);
                assert_ne!(label, definition.name_key, "{}", definition.code);
                assert!(!label.trim().is_empty());
            }
        }
        for group in ADMIN_PERMISSION_GROUPS {
            for locale in [Locale::ZhCn, Locale::EnUs] {
                let label = Messages::get_locale(locale, group.name_key, &[]);
                assert_ne!(label, group.name_key, "{}", group.code);
                assert!(!label.trim().is_empty());
            }
        }
    }

    #[test]
    fn wildcard_role_grants_every_permission() {
        let authorization = AdminAuthorization::from_roles(vec![AdminRoleGrant {
            id: SUPER_ADMIN_ROLE_ID.to_string(),
            name: "Super Administrator".to_string(),
            code: SUPER_ADMIN_ROLE_CODE.to_string(),
            permissions: vec![ADMIN_PERMISSION_WILDCARD.to_string()],
        }]);
        assert!(authorization.is_super_admin());
        assert!(authorization.has_permission("dashboard:view"));
        assert!(authorization.has_permission("security:administrator:manage"));
        assert!(authorization.has_permission("unknown:permission"));
    }

    #[test]
    fn explicit_permissions_are_deduplicated_and_deny_unlisted_codes() {
        let authorization = AdminAuthorization::from_roles(vec![
            AdminRoleGrant {
                id: "r1".to_string(),
                name: "Reader".to_string(),
                code: "reader".to_string(),
                permissions: vec!["app:view".to_string(), "audit:view".to_string()],
            },
            AdminRoleGrant {
                id: "r2".to_string(),
                name: "App reader".to_string(),
                code: "app_reader".to_string(),
                permissions: vec!["app:view".to_string()],
            },
        ]);
        assert_eq!(
            authorization.permissions,
            vec!["app:view".to_string(), "audit:view".to_string()]
        );
        assert!(authorization.has_permission("app:view"));
        assert!(authorization.has_permission("audit:view"));
        assert!(!authorization.has_permission("app:manage"));
        assert!(!authorization.has_permission(ADMIN_PERMISSION_WILDCARD));
        assert!(!authorization.is_super_admin());
    }

    #[test]
    fn empty_authorization_denies_everything() {
        let authorization = AdminAuthorization::default();
        assert!(!authorization.has_permission("dashboard:view"));
        assert!(!authorization.is_super_admin());
        assert!(authorization.roles.is_empty());
    }
}
