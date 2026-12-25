use brainid_user_group::{
    DynamicGroupError, GROUP_TYPE_DYNAMIC, GROUP_TYPE_STATIC, GroupRule, preview_rule,
    refresh_all_dynamic_groups, refresh_group, refresh_group_in_transaction,
};
use sqlx::PgPool;
use sqlx::postgres::{PgConnectOptions, PgPoolOptions};

const SUBTREE_RULE: &str = r#"{"match":"all","conditions":[{"field":"organization","operator":"in_subtree","value":["org-root"]}]}"#;

fn rule(raw: &str) -> GroupRule {
    let parsed = brainid_user_group::parse_rule(raw).expect("valid rule JSON");
    brainid_user_group::validate_rule(&parsed).expect("valid rule");
    parsed
}

async fn test_environment() -> Option<(PgPool, PgPool, String)> {
    let url = std::env::var("BRAINID_TEST_DATABASE_URL")
        .ok()
        .filter(|value| !value.is_empty())?;
    let options: PgConnectOptions = url.parse().expect("valid test database URL");
    let admin = PgPoolOptions::new()
        .max_connections(1)
        .connect_with(options.clone())
        .await
        .expect("connect to test database");
    let schema = format!("brainid_user_group_test_{}", uuid::Uuid::new_v4().simple());
    sqlx::query(&format!("CREATE SCHEMA \"{schema}\""))
        .execute(&admin)
        .await
        .expect("create test schema");
    let pool = PgPoolOptions::new()
        .max_connections(4)
        .connect_with(options.options([("search_path", format!("{schema},public"))]))
        .await
        .expect("connect to test schema");
    brainid_core::migrations::migrate(&pool)
        .await
        .expect("apply migrations");
    Some((admin, pool, schema))
}

async fn drop_schema(admin: &PgPool, schema: &str) {
    sqlx::query(&format!("DROP SCHEMA IF EXISTS \"{schema}\" CASCADE"))
        .execute(admin)
        .await
        .expect("drop test schema");
}

async fn seed_org(pool: &PgPool, id: &str, name: &str, path: &str, display_path: &str) {
    sqlx::query(
        "INSERT INTO brainid_organization (id_, name_, code_, type_, path_, display_path, data_origin, is_enabled, create_by, update_by, is_deleted) VALUES ($1, $2, $3, 'department', $4, $5, 'manual', TRUE, 'test', 'test', FALSE)",
    )
    .bind(id)
    .bind(name)
    .bind(format!("code-{id}"))
    .bind(path)
    .bind(display_path)
    .execute(pool)
    .await
    .expect("seed organization");
}

async fn seed_user(
    pool: &PgPool,
    id: &str,
    username: &str,
    status: &str,
    email_verified: bool,
    auth_total: i64,
    deleted: bool,
) {
    sqlx::query(
        "INSERT INTO brainid_user (id_, username_, password_, email_, full_name, data_origin, status_, email_verified, auth_total, is_deleted, create_by, update_by) VALUES ($1, $2, 'hash', $3, $4, 'manual', $5, $6, $7, $8, 'test', 'test')",
    )
    .bind(id)
    .bind(username)
    .bind(format!("{username}@example.com"))
    .bind(format!("{username} name"))
    .bind(status)
    .bind(email_verified)
    .bind(auth_total)
    .bind(deleted)
    .execute(pool)
    .await
    .expect("seed user");
}

async fn add_org_member(pool: &PgPool, id: &str, org_id: &str, user_id: &str) {
    sqlx::query(
        "INSERT INTO brainid_organization_member (id_, org_id, user_id, create_by, update_by, is_deleted) VALUES ($1, $2, $3, 'test', 'test', FALSE)",
    )
    .bind(id)
    .bind(org_id)
    .bind(user_id)
    .execute(pool)
    .await
    .expect("seed organization member");
}

async fn seed_group(
    pool: &PgPool,
    id: &str,
    group_type: &str,
    filter_rule: Option<&str>,
    enabled: bool,
) {
    sqlx::query(
        "INSERT INTO brainid_user_group (id_, name_, code_, group_type, filter_rule, is_enabled, create_by, update_by, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, 'test', 'test', FALSE)",
    )
    .bind(id)
    .bind(format!("name-{id}"))
    .bind(format!("code-{id}"))
    .bind(group_type)
    .bind(filter_rule)
    .bind(enabled)
    .execute(pool)
    .await
    .expect("seed user group");
}

async fn active_members(pool: &PgPool, group_id: &str) -> Vec<String> {
    sqlx::query_scalar(
        "SELECT user_id FROM brainid_user_group_member WHERE group_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY user_id",
    )
    .bind(group_id)
    .fetch_all(pool)
    .await
    .expect("read active members")
}

async fn seed_base_users(pool: &PgPool) {
    seed_org(pool, "org-root", "Root", "/org-root", "/Root").await;
    seed_org(
        pool,
        "org-child",
        "Child",
        "/org-root/org-child",
        "/Root/Child",
    )
    .await;
    seed_org(pool, "org-other", "Other", "/org-other", "/Other").await;
    seed_user(pool, "u-alice", "alice", "enabled", true, 3, false).await;
    seed_user(pool, "u-bob", "bob", "disabled", false, 0, false).await;
    seed_user(pool, "u-carol", "carol", "enabled", true, 1, false).await;
    seed_user(pool, "u-dave", "dave", "enabled", true, 5, true).await;
    seed_user(pool, "u-erin", "erin", "enabled", false, 0, false).await;
    add_org_member(pool, "om-1", "org-child", "u-alice").await;
    add_org_member(pool, "om-2", "org-root", "u-bob").await;
    add_org_member(pool, "om-3", "org-other", "u-carol").await;
    add_org_member(pool, "om-4", "org-child", "u-dave").await;
}

#[tokio::test]
async fn preview_refresh_and_refresh_all_follow_membership_changes() {
    let Some((admin, pool, schema)) = test_environment().await else {
        return;
    };
    seed_base_users(&pool).await;
    seed_group(
        &pool,
        "group-main",
        GROUP_TYPE_DYNAMIC,
        Some(SUBTREE_RULE),
        true,
    )
    .await;

    let preview = preview_rule(&pool, &rule(SUBTREE_RULE))
        .await
        .expect("preview succeeds");
    assert_eq!(preview.total, 2);
    let ids: Vec<&str> = preview.users.iter().map(|user| user.id.as_str()).collect();
    assert_eq!(ids, vec!["u-alice", "u-bob"]);
    let alice = preview
        .users
        .iter()
        .find(|user| user.id == "u-alice")
        .expect("alice is sampled");
    assert_eq!(alice.username.as_deref(), Some("alice"));
    assert_eq!(alice.full_name.as_deref(), Some("alice name"));
    assert_eq!(alice.email.as_deref(), Some("alice@example.com"));
    assert_eq!(alice.org_display_path.as_deref(), Some("/Root/Child"));

    let first = refresh_group(&pool, "group-main")
        .await
        .expect("refresh succeeds");
    assert_eq!((first.total, first.added, first.removed), (2, 2, 0));
    let stored: Option<chrono::NaiveDateTime> = sqlx::query_scalar(
        "SELECT last_refresh_time FROM brainid_user_group WHERE id_ = 'group-main'",
    )
    .fetch_one(&pool)
    .await
    .expect("read last refresh time");
    assert_eq!(stored, Some(first.last_refresh_time));
    assert_eq!(
        active_members(&pool, "group-main").await,
        vec!["u-alice", "u-bob"]
    );
    let created_by: String = sqlx::query_scalar(
        "SELECT create_by FROM brainid_user_group_member WHERE group_id = 'group-main' AND user_id = 'u-alice' AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .fetch_one(&pool)
    .await
    .expect("read member actor");
    assert_eq!(created_by, "SYSTEM");

    let unchanged = refresh_group(&pool, "group-main")
        .await
        .expect("second refresh succeeds");
    assert_eq!(
        (unchanged.total, unchanged.added, unchanged.removed),
        (2, 0, 0)
    );

    let verified_rule =
        r#"{"match":"all","conditions":[{"field":"emailVerified","operator":"eq","value":true}]}"#;
    let verified = refresh_group_with_rule(&pool, "group-main", verified_rule).await;
    assert_eq!(
        (verified.total, verified.added, verified.removed),
        (2, 1, 1)
    );
    assert_eq!(
        active_members(&pool, "group-main").await,
        vec!["u-alice", "u-carol"]
    );

    let enabled_rule =
        r#"{"match":"all","conditions":[{"field":"status","operator":"in","value":["enabled"]}]}"#;
    let enabled = refresh_group_with_rule(&pool, "group-main", enabled_rule).await;
    assert_eq!((enabled.total, enabled.added, enabled.removed), (3, 1, 0));
    assert_eq!(
        active_members(&pool, "group-main").await,
        vec!["u-alice", "u-carol", "u-erin"]
    );

    sqlx::query("UPDATE brainid_user_group SET is_enabled = FALSE WHERE id_ = 'group-main'")
        .execute(&pool)
        .await
        .expect("disable group");
    let error = refresh_group(&pool, "group-main")
        .await
        .expect_err("disabled group cannot refresh");
    assert!(matches!(error, DynamicGroupError::Disabled(_)));
    sqlx::query("UPDATE brainid_user_group SET is_enabled = TRUE WHERE id_ = 'group-main'")
        .execute(&pool)
        .await
        .expect("enable group");
    assert_eq!(
        active_members(&pool, "group-main").await,
        vec!["u-alice", "u-carol", "u-erin"]
    );

    seed_group(&pool, "group-static", GROUP_TYPE_STATIC, None, true).await;
    let error = refresh_group(&pool, "group-static")
        .await
        .expect_err("static group cannot refresh");
    assert!(matches!(error, DynamicGroupError::NotDynamic(_)));
    let error = refresh_group(&pool, "missing-group")
        .await
        .expect_err("missing group cannot refresh");
    assert!(matches!(error, DynamicGroupError::NotFound(_)));

    seed_group(
        &pool,
        "group-invalid",
        GROUP_TYPE_DYNAMIC,
        Some(r#"{"match":"all","conditions":[]}"#),
        true,
    )
    .await;
    let error = refresh_group(&pool, "group-invalid")
        .await
        .expect_err("empty rule cannot refresh");
    assert!(matches!(error, DynamicGroupError::InvalidRule(_)));

    seed_group(
        &pool,
        "group-second",
        GROUP_TYPE_DYNAMIC,
        Some(SUBTREE_RULE),
        true,
    )
    .await;
    let error = refresh_all_dynamic_groups(&pool)
        .await
        .expect_err("a failing group is reported");
    assert!(matches!(error, DynamicGroupError::InvalidRule(_)));
    assert_eq!(
        active_members(&pool, "group-second").await,
        vec!["u-alice", "u-bob"]
    );

    sqlx::query("DELETE FROM brainid_user_group WHERE id_ = 'group-invalid'")
        .execute(&pool)
        .await
        .expect("remove invalid group");
    let carol_rule = r#"{"match":"all","conditions":[{"field":"email","operator":"eq","value":"CAROL@example.com"}]}"#;
    sqlx::query("UPDATE brainid_user_group SET filter_rule = $1 WHERE id_ = 'group-second'")
        .bind(carol_rule)
        .execute(&pool)
        .await
        .expect("update second group rule");
    refresh_all_dynamic_groups(&pool)
        .await
        .expect("all enabled dynamic groups refresh");
    assert_eq!(active_members(&pool, "group-second").await, vec!["u-carol"]);
    assert_eq!(
        active_members(&pool, "group-main").await,
        vec!["u-alice", "u-carol", "u-erin"]
    );

    for index in 0..25 {
        seed_user(
            &pool,
            &format!("u-extra-{index:02}"),
            &format!("extra-{index:02}"),
            "enabled",
            false,
            0,
            false,
        )
        .await;
    }
    let all_users_rule =
        r#"{"match":"all","conditions":[{"field":"username","operator":"is_not_empty"}]}"#;
    let capped = preview_rule(&pool, &rule(all_users_rule))
        .await
        .expect("preview succeeds");
    assert_eq!(capped.total, 29);
    assert_eq!(capped.users.len(), 20);
    let mut sorted: Vec<&str> = capped.users.iter().map(|user| user.id.as_str()).collect();
    sorted.sort();
    assert_eq!(
        sorted,
        capped
            .users
            .iter()
            .map(|user| user.id.as_str())
            .collect::<Vec<_>>()
    );

    drop_schema(&admin, &schema).await;
}

async fn refresh_group_with_rule(
    pool: &PgPool,
    group_id: &str,
    raw_rule: &str,
) -> brainid_user_group::RefreshResult {
    sqlx::query("UPDATE brainid_user_group SET filter_rule = $1 WHERE id_ = $2")
        .bind(raw_rule)
        .bind(group_id)
        .execute(pool)
        .await
        .expect("update group rule");
    refresh_group(pool, group_id)
        .await
        .expect("refresh succeeds")
}

#[tokio::test]
async fn refresh_cleans_stale_membership_rows_and_readds_removed_users() {
    let Some((admin, pool, schema)) = test_environment().await else {
        return;
    };
    seed_org(&pool, "org-root", "Root", "/org-root", "/Root").await;
    seed_org(
        &pool,
        "org-child",
        "Child",
        "/org-root/org-child",
        "/Root/Child",
    )
    .await;
    seed_user(&pool, "u-reuse", "reuse", "enabled", true, 0, false).await;
    add_org_member(&pool, "om-1", "org-child", "u-reuse").await;
    seed_group(
        &pool,
        "group-reuse",
        GROUP_TYPE_DYNAMIC,
        Some(SUBTREE_RULE),
        true,
    )
    .await;
    sqlx::query(
        "INSERT INTO brainid_user_group_member (id_, group_id, user_id, create_by, update_by, is_deleted, create_time, update_time) VALUES ('stale-row', 'group-reuse', 'u-reuse', 'test', 'test', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
    )
    .execute(&pool)
    .await
    .expect("seed stale membership row");

    let first = refresh_group(&pool, "group-reuse")
        .await
        .expect("refresh succeeds");
    assert_eq!((first.total, first.added, first.removed), (1, 1, 0));
    let rows: Vec<(String, bool)> = sqlx::query_as(
        "SELECT id_, COALESCE(is_deleted, FALSE) FROM brainid_user_group_member WHERE group_id = 'group-reuse' AND user_id = 'u-reuse' ORDER BY id_",
    )
    .fetch_all(&pool)
    .await
    .expect("read membership rows");
    assert_eq!(rows.len(), 1);
    assert!(rows[0].0 != "stale-row");
    assert!(!rows[0].1);

    sqlx::query("UPDATE brainid_user SET status_ = 'disabled' WHERE id_ = 'u-reuse'")
        .execute(&pool)
        .await
        .expect("disable user");
    let removed = refresh_group_with_rule(
        &pool,
        "group-reuse",
        r#"{"match":"all","conditions":[{"field":"status","operator":"in","value":["enabled"]}]}"#,
    )
    .await;
    assert_eq!((removed.total, removed.added, removed.removed), (0, 0, 1));
    assert!(active_members(&pool, "group-reuse").await.is_empty());

    sqlx::query("UPDATE brainid_user SET status_ = 'enabled' WHERE id_ = 'u-reuse'")
        .execute(&pool)
        .await
        .expect("enable user");
    let re_added = refresh_group(&pool, "group-reuse")
        .await
        .expect("refresh succeeds");
    assert_eq!(
        (re_added.total, re_added.added, re_added.removed),
        (1, 1, 0)
    );
    assert_eq!(active_members(&pool, "group-reuse").await, vec!["u-reuse"]);
    let total_rows: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM brainid_user_group_member WHERE group_id = 'group-reuse' AND user_id = 'u-reuse'",
    )
    .fetch_one(&pool)
    .await
    .expect("count membership rows");
    assert_eq!(total_rows, 1);

    drop_schema(&admin, &schema).await;
}

#[tokio::test]
async fn identity_bound_requires_active_bindings_to_live_third_party_users() {
    let Some((admin, pool, schema)) = test_environment().await else {
        return;
    };
    seed_base_users(&pool).await;
    sqlx::query(
        "INSERT INTO brainid_third_party_user (id_, create_by, update_by, is_deleted) VALUES ('tp-alice', 'test', 'test', FALSE), ('tp-bob', 'test', 'test', FALSE), ('tp-carol', 'test', 'test', TRUE)",
    )
    .execute(&pool)
    .await
    .expect("seed third party users");
    sqlx::query(
        "INSERT INTO brainid_user_idp_bind (id_, user_id, third_party_user_id, create_by, update_by, is_deleted) VALUES ('bind-alice', 'u-alice', 'tp-alice', 'test', 'test', FALSE), ('bind-bob', 'u-bob', 'tp-bob', 'test', 'test', TRUE), ('bind-carol', 'u-carol', 'tp-carol', 'test', 'test', FALSE)",
    )
    .execute(&pool)
    .await
    .expect("seed user identity bindings");

    let bound_rule =
        r#"{"match":"all","conditions":[{"field":"identityBound","operator":"eq","value":true}]}"#;
    let bound = preview_rule(&pool, &rule(bound_rule))
        .await
        .expect("preview succeeds");
    assert_eq!(bound.total, 1);
    assert_eq!(bound.users.len(), 1);
    assert_eq!(bound.users[0].id, "u-alice");

    let unbound_rule =
        r#"{"match":"all","conditions":[{"field":"identityBound","operator":"eq","value":false}]}"#;
    let unbound = preview_rule(&pool, &rule(unbound_rule))
        .await
        .expect("preview succeeds");
    assert_eq!(unbound.total, 3);
    let unbound_ids: Vec<&str> = unbound.users.iter().map(|user| user.id.as_str()).collect();
    assert_eq!(unbound_ids, vec!["u-bob", "u-carol", "u-erin"]);

    drop_schema(&admin, &schema).await;
}

#[tokio::test]
async fn refresh_group_in_transaction_follows_the_callers_transaction_boundary() {
    let Some((admin, pool, schema)) = test_environment().await else {
        return;
    };
    seed_base_users(&pool).await;
    seed_group(
        &pool,
        "group-main",
        GROUP_TYPE_DYNAMIC,
        Some(SUBTREE_RULE),
        true,
    )
    .await;

    let mut tx = pool.begin().await.expect("begin caller transaction");
    let rolled_back = refresh_group_in_transaction(&mut tx, "group-main")
        .await
        .expect("refresh succeeds inside the caller transaction");
    assert_eq!(
        (rolled_back.total, rolled_back.added, rolled_back.removed),
        (2, 2, 0)
    );
    tx.rollback().await.expect("rollback caller transaction");
    assert!(active_members(&pool, "group-main").await.is_empty());
    let last_refresh_time: Option<chrono::NaiveDateTime> = sqlx::query_scalar(
        "SELECT last_refresh_time FROM brainid_user_group WHERE id_ = 'group-main'",
    )
    .fetch_one(&pool)
    .await
    .expect("read last refresh time");
    assert!(last_refresh_time.is_none());

    let mut tx = pool.begin().await.expect("begin caller transaction");
    let committed = refresh_group_in_transaction(&mut tx, "group-main")
        .await
        .expect("refresh succeeds inside the caller transaction");
    tx.commit().await.expect("commit caller transaction");
    assert_eq!(
        (committed.total, committed.added, committed.removed),
        (2, 2, 0)
    );
    assert_eq!(
        active_members(&pool, "group-main").await,
        vec!["u-alice", "u-bob"]
    );

    drop_schema(&admin, &schema).await;
}
