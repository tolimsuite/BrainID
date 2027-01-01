use std::collections::{BTreeMap, BTreeSet};
use std::time::{Duration, Instant};

use roxmltree::{Document, Node};
use sqlx::{Connection, PgConnection, PgPool};

const MIGRATION_FILES: &[(&str, &str)] = &[
    (
        "db/1.1.0-changelog.xml",
        include_str!("../../../migrations/db/1.1.0-changelog.xml"),
    ),
    (
        "db/1.2.0-changelog.xml",
        include_str!("../../../migrations/db/1.2.0-changelog.xml"),
    ),
    (
        "db/1.3.0-changelog.xml",
        include_str!("../../../migrations/db/1.3.0-changelog.xml"),
    ),
    (
        "db/1.4.0-changelog.xml",
        include_str!("../../../migrations/db/1.4.0-changelog.xml"),
    ),
    (
        "db/1.4.1-changelog.xml",
        include_str!("../../../migrations/db/1.4.1-changelog.xml"),
    ),
    (
        "db/1.4.2-changelog.xml",
        include_str!("../../../migrations/db/1.4.2-changelog.xml"),
    ),
    (
        "db/1.4.3-changelog.xml",
        include_str!("../../../migrations/db/1.4.3-changelog.xml"),
    ),
    (
        "db/1.4.4-changelog.xml",
        include_str!("../../../migrations/db/1.4.4-changelog.xml"),
    ),
    (
        "db/1.5.0-changelog.xml",
        include_str!("../../../migrations/db/1.5.0-changelog.xml"),
    ),
    (
        "db/1.5.1-user-unique-preflight-changelog.xml",
        include_str!("../../../migrations/db/1.5.1-user-unique-preflight-changelog.xml"),
    ),
    (
        "db/1.5.1-changelog.xml",
        include_str!("../../../migrations/db/1.5.1-changelog.xml"),
    ),
    (
        "db/1.6.0-changelog.xml",
        include_str!("../../../migrations/db/1.6.0-changelog.xml"),
    ),
    (
        "db/1.7.0-changelog.xml",
        include_str!("../../../migrations/db/1.7.0-changelog.xml"),
    ),
    (
        "db/1.8.0-changelog.xml",
        include_str!("../../../migrations/db/1.8.0-changelog.xml"),
    ),
    (
        "db/1.9.0-changelog.xml",
        include_str!("../../../migrations/db/1.9.0-changelog.xml"),
    ),
    (
        "db/1.10.0-changelog.xml",
        include_str!("../../../migrations/db/1.10.0-changelog.xml"),
    ),
    (
        "db/1.11.0-changelog.xml",
        include_str!("../../../migrations/db/1.11.0-changelog.xml"),
    ),
    (
        "db/1.12.0-changelog.xml",
        include_str!("../../../migrations/db/1.12.0-changelog.xml"),
    ),
    (
        "db/1.13.0-changelog.xml",
        include_str!("../../../migrations/db/1.13.0-changelog.xml"),
    ),
    (
        "db/1.13.1-changelog.xml",
        include_str!("../../../migrations/db/1.13.1-changelog.xml"),
    ),
    (
        "db/1.14.0-changelog.xml",
        include_str!("../../../migrations/db/1.14.0-changelog.xml"),
    ),
    (
        "db/1.15.0-changelog.xml",
        include_str!("../../../migrations/db/1.15.0-changelog.xml"),
    ),
];

const MIGRATION_LOCK_KEY: i64 = 0x0042_5241_494e_4944;
const MIGRATION_LOCK_OWNER_PREFIX: &str = "brainid-migrator:";
const MIGRATION_LOCK_TIMEOUT: Duration = Duration::from_secs(300);
const MIGRATION_LOCK_POLL_INTERVAL: Duration = Duration::from_millis(250);

const HISTORY_TABLE_DDL: &str = "
CREATE TABLE IF NOT EXISTS brainid_changelog_table (
    id VARCHAR(255) NOT NULL,
    author VARCHAR(255) NOT NULL,
    filename VARCHAR(255) NOT NULL,
    dateexecuted TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    orderexecuted INTEGER NOT NULL,
    exectype VARCHAR(10) NOT NULL,
    md5sum VARCHAR(35),
    description VARCHAR(255),
    comments VARCHAR(255),
    tag VARCHAR(255),
    liquibase VARCHAR(20),
    contexts VARCHAR(255),
    labels VARCHAR(255),
    deployment_id VARCHAR(10)
)";

const LOCK_TABLE_DDL: &str = "
CREATE TABLE IF NOT EXISTS brainid_changelog_lock_table (
    id INTEGER NOT NULL PRIMARY KEY,
    locked BOOLEAN NOT NULL,
    lockgranted TIMESTAMP WITHOUT TIME ZONE,
    lockedby VARCHAR(255)
)";

#[derive(Debug, thiserror::Error)]
pub enum MigrationError {
    #[error("database error: {0}")]
    Database(#[from] sqlx::Error),
    #[error("invalid migration definition: {0}")]
    InvalidDefinition(String),
    #[error("failed to apply migration {changeset}: {source}")]
    Apply {
        changeset: String,
        #[source]
        source: sqlx::Error,
    },
    #[error("timed out waiting for the database migration lock")]
    LockTimeout,
}

#[derive(Debug)]
struct ChangeSet {
    id: String,
    author: String,
    filename: String,
    statements: Vec<String>,
}

pub async fn migrate(pool: &PgPool) -> Result<(), MigrationError> {
    let changesets = load_changesets()?;
    let mut connection = pool.acquire().await?;
    sqlx::query("SELECT pg_advisory_lock($1)")
        .bind(MIGRATION_LOCK_KEY)
        .execute(&mut *connection)
        .await?;
    let result = migrate_locked(&mut connection, &changesets).await;
    let _ = sqlx::query("SELECT pg_advisory_unlock($1)")
        .bind(MIGRATION_LOCK_KEY)
        .execute(&mut *connection)
        .await;
    result
}

async fn migrate_locked(
    connection: &mut PgConnection,
    changesets: &[ChangeSet],
) -> Result<(), MigrationError> {
    ensure_migration_tables(connection).await?;
    let owner = format!("{MIGRATION_LOCK_OWNER_PREFIX}{}", uuid::Uuid::new_v4());
    acquire_migration_lock(connection, &owner, MIGRATION_LOCK_TIMEOUT).await?;
    let result = apply_migrations(connection, changesets).await;
    let release = release_migration_lock(connection, &owner).await;
    result?;
    release
}

async fn ensure_migration_tables(connection: &mut PgConnection) -> Result<(), MigrationError> {
    sqlx::query(HISTORY_TABLE_DDL)
        .execute(&mut *connection)
        .await?;
    sqlx::query(LOCK_TABLE_DDL)
        .execute(&mut *connection)
        .await?;
    sqlx::query(
        "INSERT INTO brainid_changelog_lock_table (id, locked) VALUES (1, FALSE) ON CONFLICT (id) DO NOTHING",
    )
    .execute(&mut *connection)
    .await?;
    Ok(())
}

async fn acquire_migration_lock(
    connection: &mut PgConnection,
    owner: &str,
    timeout: Duration,
) -> Result<(), MigrationError> {
    let deadline = Instant::now() + timeout;
    let stale_owner = format!("{MIGRATION_LOCK_OWNER_PREFIX}%");
    loop {
        let acquired = sqlx::query(
            "UPDATE brainid_changelog_lock_table \
             SET locked = TRUE, lockgranted = CURRENT_TIMESTAMP, lockedby = $1 \
             WHERE id = 1 AND (locked = FALSE OR lockedby LIKE $2)",
        )
        .bind(owner)
        .bind(&stale_owner)
        .execute(&mut *connection)
        .await?;
        if acquired.rows_affected() == 1 {
            return Ok(());
        }
        if Instant::now() >= deadline {
            return Err(MigrationError::LockTimeout);
        }
        tokio::time::sleep(MIGRATION_LOCK_POLL_INTERVAL).await;
    }
}

async fn release_migration_lock(
    connection: &mut PgConnection,
    owner: &str,
) -> Result<(), MigrationError> {
    sqlx::query(
        "UPDATE brainid_changelog_lock_table \
         SET locked = FALSE, lockgranted = NULL, lockedby = NULL \
         WHERE id = 1 AND locked = TRUE AND lockedby = $1",
    )
    .bind(owner)
    .execute(&mut *connection)
    .await?;
    Ok(())
}

async fn apply_migrations(
    connection: &mut PgConnection,
    changesets: &[ChangeSet],
) -> Result<(), MigrationError> {
    let applied: BTreeSet<String> = sqlx::query_scalar(
        "SELECT id FROM brainid_changelog_table          WHERE exectype IN ('EXECUTED', 'RERAN', 'MARK_RAN')",
    )
    .fetch_all(&mut *connection)
    .await?
    .into_iter()
    .collect();
    for changeset in changesets {
        if applied.contains(&changeset.id) {
            continue;
        }
        let mut transaction = connection.begin().await?;
        for statement in &changeset.statements {
            sqlx::query(statement)
                .execute(&mut *transaction)
                .await
                .map_err(|source| MigrationError::Apply {
                    changeset: changeset.id.clone(),
                    source,
                })?;
        }
        sqlx::query(
            "INSERT INTO brainid_changelog_table              (id, author, filename, dateexecuted, orderexecuted, exectype)              VALUES ($1, $2, $3, CURRENT_TIMESTAMP,                  (SELECT COALESCE(MAX(orderexecuted), 0) + 1 FROM brainid_changelog_table), \
                 'EXECUTED')",
        )
        .bind(&changeset.id)
        .bind(&changeset.author)
        .bind(&changeset.filename)
        .execute(&mut *transaction)
        .await?;
        transaction.commit().await?;
        tracing::info!(changeset = %changeset.id, "{}", brainid_support::i18n::Messages::get0("log.core.database.migration_applied"));
    }
    Ok(())
}

fn load_changesets() -> Result<Vec<ChangeSet>, MigrationError> {
    let mut changesets = Vec::new();
    for &(filename, xml) in MIGRATION_FILES {
        let document = Document::parse(xml)
            .map_err(|error| invalid_definition(filename, &error.to_string()))?;
        let root = document.root_element();
        if root.tag_name().name() != "databaseChangeLog" {
            return Err(invalid_definition(
                filename,
                "root element must be databaseChangeLog",
            ));
        }
        let mut properties = BTreeMap::new();
        for node in root.children().filter(|node| node.is_element()) {
            if node.tag_name().name() == "property" {
                let name = node
                    .attribute("name")
                    .ok_or_else(|| invalid_definition(filename, "property missing name"))?;
                let value = node
                    .attribute("value")
                    .ok_or_else(|| invalid_definition(filename, "property missing value"))?;
                properties.insert(name.to_string(), value.to_string());
            }
        }
        for node in root.children().filter(|node| node.is_element()) {
            match node.tag_name().name() {
                "property" => {}
                "changeSet" => {
                    let changeset = parse_changeset(filename, &node, &properties)
                        .map_err(|message| invalid_definition(filename, &message))?;
                    changesets.push(changeset);
                }
                other => {
                    return Err(invalid_definition(
                        filename,
                        &format!("unsupported top-level element <{other}>"),
                    ));
                }
            }
        }
    }
    Ok(changesets)
}

fn invalid_definition(filename: &str, message: &str) -> MigrationError {
    MigrationError::InvalidDefinition(format!("{filename}: {message}"))
}

fn parse_changeset(
    filename: &str,
    node: &Node<'_, '_>,
    properties: &BTreeMap<String, String>,
) -> Result<ChangeSet, String> {
    let id = node
        .attribute("id")
        .ok_or_else(|| "changeSet is missing id".to_string())?
        .to_string();
    let author = node
        .attribute("author")
        .ok_or_else(|| "changeSet is missing author".to_string())?
        .to_string();
    let mut statements = Vec::new();
    for child in node.children().filter(|node| node.is_element()) {
        let context = |message: String| format!("changeset {id}: {message}");
        match child.tag_name().name() {
            "createTable" => {
                let statement = create_table(child, properties).map_err(context)?;
                statements.push(statement);
            }
            "createIndex" => {
                let statement = create_index(child, properties).map_err(context)?;
                statements.push(statement);
            }
            "modifyDataType" => {
                let statement = modify_data_type(child, properties).map_err(context)?;
                statements.push(statement);
            }
            "addColumn" => {
                let rendered = add_column(child, properties).map_err(context)?;
                statements.extend(rendered);
            }
            "dropTable" => {
                let table = resolve_attribute(child, "tableName", properties).map_err(context)?;
                statements.push(format!("DROP TABLE {}", quote_identifier(&table)));
            }
            "addUniqueConstraint" => {
                let statement = add_unique_constraint(child, properties).map_err(context)?;
                statements.push(statement);
            }
            "addForeignKeyConstraint" => {
                let statement = add_foreign_key_constraint(child, properties).map_err(context)?;
                statements.push(statement);
            }
            "sql" => {
                let raw = child
                    .text()
                    .ok_or_else(|| context("sql element is empty".to_string()))?;
                let statement = resolve_properties(raw.trim(), properties).map_err(context)?;
                statements.push(statement.trim_end_matches(';').trim_end().to_string());
            }
            "rollback" | "validCheckSum" => {}
            other => return Err(context(format!("unsupported change <{other}>"))),
        }
    }
    if statements.is_empty() {
        return Err(format!("changeset {id} has no changes"));
    }
    Ok(ChangeSet {
        id,
        author,
        filename: filename.to_string(),
        statements,
    })
}

fn create_table(
    node: Node<'_, '_>,
    properties: &BTreeMap<String, String>,
) -> Result<String, String> {
    let table = resolve_attribute(node, "tableName", properties)?;
    let columns: Vec<String> = node
        .children()
        .filter(|child| child.is_element() && child.tag_name().name() == "column")
        .map(|child| column_sql(child, properties))
        .collect::<Result<_, _>>()?;
    if columns.is_empty() {
        return Err(format!("table {table} has no columns"));
    }
    Ok(format!(
        "CREATE TABLE {} ({})",
        quote_identifier(&table),
        columns.join(", ")
    ))
}

fn create_index(
    node: Node<'_, '_>,
    properties: &BTreeMap<String, String>,
) -> Result<String, String> {
    let table = resolve_attribute(node, "tableName", properties)?;
    let name = resolve_attribute(node, "indexName", properties)?;
    let columns: Vec<String> = node
        .children()
        .filter(|child| child.is_element() && child.tag_name().name() == "column")
        .map(|child| {
            resolve_attribute(child, "name", properties).map(|name| quote_identifier(&name))
        })
        .collect::<Result<_, _>>()?;
    if columns.is_empty() {
        return Err(format!("index {name} has no columns"));
    }
    let unique = if node.attribute("unique") == Some("true") {
        "UNIQUE "
    } else {
        ""
    };
    Ok(format!(
        "CREATE {unique}INDEX {} ON {} ({})",
        quote_identifier(&name),
        quote_identifier(&table),
        columns.join(", ")
    ))
}

fn modify_data_type(
    node: Node<'_, '_>,
    properties: &BTreeMap<String, String>,
) -> Result<String, String> {
    let table = resolve_attribute(node, "tableName", properties)?;
    let column = resolve_attribute(node, "columnName", properties)?;
    let data_type = resolve_attribute(node, "newDataType", properties)?;
    Ok(format!(
        "ALTER TABLE {} ALTER COLUMN {} TYPE {data_type}",
        quote_identifier(&table),
        quote_identifier(&column)
    ))
}

fn add_column(
    node: Node<'_, '_>,
    properties: &BTreeMap<String, String>,
) -> Result<Vec<String>, String> {
    let table = resolve_attribute(node, "tableName", properties)?;
    let columns: Vec<String> = node
        .children()
        .filter(|child| child.is_element() && child.tag_name().name() == "column")
        .map(|child| column_sql(child, properties))
        .collect::<Result<_, _>>()?;
    if columns.is_empty() {
        return Err(format!("addColumn on {table} has no columns"));
    }
    Ok(columns
        .into_iter()
        .map(|column| {
            format!(
                "ALTER TABLE {} ADD COLUMN {column}",
                quote_identifier(&table)
            )
        })
        .collect())
}

fn add_unique_constraint(
    node: Node<'_, '_>,
    properties: &BTreeMap<String, String>,
) -> Result<String, String> {
    let table = resolve_attribute(node, "tableName", properties)?;
    let constraint = resolve_attribute(node, "constraintName", properties)?;
    let columns = resolve_attribute(node, "columnNames", properties)?;
    let columns = quote_column_list(&columns)?;
    Ok(format!(
        "ALTER TABLE {} ADD CONSTRAINT {} UNIQUE ({columns})",
        quote_identifier(&table),
        quote_identifier(&constraint)
    ))
}

fn add_foreign_key_constraint(
    node: Node<'_, '_>,
    properties: &BTreeMap<String, String>,
) -> Result<String, String> {
    let table = resolve_attribute(node, "baseTableName", properties)?;
    let constraint = resolve_attribute(node, "constraintName", properties)?;
    let base_columns = quote_column_list(&resolve_attribute(node, "baseColumnNames", properties)?)?;
    let referenced_table = resolve_attribute(node, "referencedTableName", properties)?;
    let referenced_columns = quote_column_list(&resolve_attribute(
        node,
        "referencedColumnNames",
        properties,
    )?)?;
    let mut statement = format!(
        "ALTER TABLE {} ADD CONSTRAINT {} FOREIGN KEY ({base_columns}) REFERENCES {} ({referenced_columns})",
        quote_identifier(&table),
        quote_identifier(&constraint),
        quote_identifier(&referenced_table)
    );
    if let Some(on_delete) = node.attribute("onDelete") {
        statement.push_str(" ON DELETE ");
        statement.push_str(on_delete);
    }
    if let Some(on_update) = node.attribute("onUpdate") {
        statement.push_str(" ON UPDATE ");
        statement.push_str(on_update);
    }
    Ok(statement)
}

fn column_sql(node: Node<'_, '_>, properties: &BTreeMap<String, String>) -> Result<String, String> {
    let name = resolve_attribute(node, "name", properties)?;
    let data_type = resolve_attribute(node, "type", properties)?;
    let mut sql = format!("{} {data_type}", quote_identifier(&name));
    if let Some(value) = node.attribute("defaultValueComputed") {
        sql.push_str(" DEFAULT ");
        sql.push_str(&resolve_properties(value, properties)?);
    } else if let Some(value) = node.attribute("defaultValueNumeric") {
        sql.push_str(" DEFAULT ");
        sql.push_str(&resolve_properties(value, properties)?);
    } else if let Some(value) = node.attribute("defaultValueBoolean") {
        let value = match value {
            "true" => "TRUE",
            "false" => "FALSE",
            other => return Err(format!("invalid boolean default {other}")),
        };
        sql.push_str(" DEFAULT ");
        sql.push_str(value);
    } else if let Some(value) = node.attribute("defaultValue") {
        let value = resolve_properties(value, properties)?;
        sql.push_str(" DEFAULT ");
        if value.parse::<i64>().is_ok() {
            sql.push_str(&value);
        } else {
            sql.push_str(&quote_literal(&value));
        }
    }
    for constraint in node
        .children()
        .filter(|child| child.is_element() && child.tag_name().name() == "constraints")
    {
        for attribute in constraint.attributes() {
            match attribute.name() {
                "nullable" if attribute.value() == "false" => sql.push_str(" NOT NULL"),
                "nullable" => {}
                "primaryKey" if attribute.value() == "true" => sql.push_str(" PRIMARY KEY"),
                "primaryKey" => {}
                other => return Err(format!("unsupported constraint {other} on column {name}")),
            }
        }
    }
    Ok(sql)
}

fn resolve_attribute(
    node: Node<'_, '_>,
    name: &str,
    properties: &BTreeMap<String, String>,
) -> Result<String, String> {
    let value = node
        .attribute(name)
        .ok_or_else(|| format!("missing {name} attribute"))?;
    resolve_properties(value, properties)
}

fn resolve_properties(
    value: &str,
    properties: &BTreeMap<String, String>,
) -> Result<String, String> {
    let mut resolved = value.to_string();
    for (name, replacement) in properties {
        resolved = resolved.replace(&format!("${{{name}}}"), replacement);
    }
    if resolved.contains("${") {
        return Err(format!("unresolved property in {value}"));
    }
    Ok(resolved)
}

fn quote_identifier(value: &str) -> String {
    format!("\"{}\"", value.replace('"', "\"\""))
}

fn quote_literal(value: &str) -> String {
    format!("'{}'", value.replace('\'', "''"))
}

fn quote_column_list(value: &str) -> Result<String, String> {
    let columns: Vec<String> = value
        .split(',')
        .map(str::trim)
        .filter(|column| !column.is_empty())
        .map(quote_identifier)
        .collect();
    if columns.is_empty() {
        return Err("column list is empty".to_string());
    }
    Ok(columns.join(", "))
}

#[cfg(test)]
mod tests {
    use super::*;
    use sqlx::postgres::{PgConnectOptions, PgPoolOptions};
    use tokio::time::timeout;

    #[test]
    fn migration_files_follow_master_order() {
        let master = include_str!("../../../migrations/db/brainid-changelog-master.xml");
        let document = Document::parse(master).expect("valid master changelog");
        let order: Vec<String> = document
            .root_element()
            .children()
            .filter(|node| node.is_element() && node.tag_name().name() == "include")
            .map(|node| node.attribute("file").expect("include file").to_string())
            .collect();
        let files: Vec<String> = MIGRATION_FILES
            .iter()
            .map(|(filename, _)| (*filename).to_string())
            .collect();
        assert_eq!(order, files);
    }

    #[test]
    fn renders_all_changesets_without_unresolved_properties() {
        let changesets = load_changesets().expect("valid migrations");
        assert_eq!(changesets.len(), 24);
        assert_eq!(
            changesets
                .iter()
                .map(|changeset| changeset.id.as_str())
                .collect::<Vec<_>>(),
            vec![
                "1.1.0",
                "1.2.0-citext",
                "1.3.0-user-type",
                "1.3.0-migrate-administrators",
                "1.3.0-drop-administrator",
                "1.4.0-cas-saml-config",
                "1.4.1-cas-proxy-saml-slo",
                "1.4.2-saml-assertion-encryption",
                "1.4.3-jwt-post-logout-redirect-uri",
                "1.4.4-open-api-scopes",
                "1.5.0-authentication-policy-and-mfa",
                "1.5.1-user-active-unique-preflight",
                "1.5.1-unique-user-active-indexes",
                "1.6.0-dynamic-user-group",
                "1.7.0-user-group-v2-and-logout-notifications",
                "1.8.0-open-api-integrations",
                "1.9.0-password-policy-mfa-rbac",
                "1.10.0-position-custom-field",
                "1.11.0-app-consent-and-access-request",
                "1.12.0-app-access-request-permissions",
                "1.13.0-audit-login-record-index",
                "1.13.1-soft-delete-partial-unique-indexes",
                "1.14.0-refresh-token-rotation-default",
                "1.15.0-widen-app-client-secret",
            ]
        );
        let statements: Vec<&str> = changesets
            .iter()
            .flat_map(|changeset| changeset.statements.iter().map(String::as_str))
            .collect();
        assert!(statements.iter().all(|statement| !statement.contains("${")));
        assert!(
            statements
                .iter()
                .any(|statement| statement == &"CREATE EXTENSION IF NOT EXISTS citext")
        );
        assert!(
            statements
                .iter()
                .any(|statement| statement.starts_with("CREATE UNIQUE INDEX"))
        );
        assert!(statements.iter().any(|statement| {
            statement.starts_with("CREATE TABLE \"brainid_authentication_policies\"")
        }));
        assert!(statements.iter().any(|statement| {
            *statement
                == "CREATE UNIQUE INDEX uk_user_phone ON brainid_user (phone_, phone_area_code) WHERE is_deleted IS NOT TRUE"
        }));
        assert!(statements.iter().any(|statement| {
            statement.contains("ROW_NUMBER() OVER (")
                && statement.contains("PARTITION BY username_")
        }));
        assert!(statements.iter().any(|statement| {
            *statement == "UPDATE brainid_user SET is_deleted = FALSE WHERE is_deleted IS NULL"
        }));
        assert!(
            statements
                .iter()
                .any(|statement| statement.contains("app:access_request:view"))
        );
        assert!(
            statements
                .iter()
                .any(|statement| statement.contains("app:access_request:manage"))
        );
        assert!(statements.iter().any(|statement| {
            statement.contains("CREATE INDEX idx_audit_actor_event_time")
                && statement.contains("brainid_audit")
        }));
    }

    async fn test_pools() -> Option<(PgPool, PgPool, String)> {
        let url = std::env::var("BRAINID_TEST_DATABASE_URL")
            .ok()
            .filter(|value| !value.is_empty())?;
        let options: PgConnectOptions = url.parse().expect("valid test database URL");
        let admin = PgPoolOptions::new()
            .max_connections(1)
            .connect_with(options.clone())
            .await
            .expect("connect to test database");
        let schema = format!("brainid_migration_test_{}", uuid::Uuid::new_v4().simple());
        sqlx::query(&format!("CREATE SCHEMA \"{schema}\""))
            .execute(&admin)
            .await
            .expect("create migration test schema");
        let pool = PgPoolOptions::new()
            .max_connections(4)
            .connect_with(options.options([("search_path", format!("{schema},public"))]))
            .await
            .expect("connect to migration test schema");
        Some((admin, pool, schema))
    }

    async fn drop_test_schema(admin: &PgPool, schema: &str) {
        sqlx::query(&format!("DROP SCHEMA IF EXISTS \"{schema}\" CASCADE"))
            .execute(admin)
            .await
            .expect("drop migration test schema");
    }

    async fn lock_state(pool: &PgPool) -> (bool, Option<String>) {
        sqlx::query_as("SELECT locked, lockedby FROM brainid_changelog_lock_table WHERE id = 1")
            .fetch_one(pool)
            .await
            .expect("read migration lock row")
    }

    async fn hold_external_lock(pool: &PgPool) {
        sqlx::query(
            "UPDATE brainid_changelog_lock_table SET locked = TRUE, lockgranted = CURRENT_TIMESTAMP, lockedby = 'liquibase-host' WHERE id = 1",
        )
        .execute(pool)
        .await
        .expect("hold external migration lock");
    }

    #[tokio::test]
    async fn migrate_releases_liquibase_lock_row() {
        let Some((admin, pool, schema)) = test_pools().await else {
            return;
        };
        migrate(&pool).await.expect("migrate test schema");
        assert_eq!(lock_state(&pool).await, (false, None));
        let applied: i64 = sqlx::query_scalar(
            "SELECT COUNT(*) FROM brainid_changelog_table WHERE exectype = 'EXECUTED'",
        )
        .fetch_one(&pool)
        .await
        .expect("count applied changesets");
        assert_eq!(applied, 15);
        drop_test_schema(&admin, &schema).await;
    }

    #[tokio::test]
    async fn migrate_waits_for_external_liquibase_lock() {
        let Some((admin, pool, schema)) = test_pools().await else {
            return;
        };
        let mut connection = pool.acquire().await.expect("acquire migration connection");
        ensure_migration_tables(&mut connection)
            .await
            .expect("create migration tables");
        drop(connection);
        hold_external_lock(&pool).await;

        let migration_pool = pool.clone();
        let mut task = tokio::spawn(async move { migrate(&migration_pool).await });
        assert!(
            timeout(Duration::from_millis(500), &mut task)
                .await
                .is_err(),
            "migration must wait for the Liquibase lock row"
        );
        sqlx::query(
            "UPDATE brainid_changelog_lock_table SET locked = FALSE, lockgranted = NULL, lockedby = NULL WHERE id = 1",
        )
        .execute(&pool)
        .await
        .expect("release external migration lock");
        timeout(Duration::from_secs(10), task)
            .await
            .expect("migration resumes after lock release")
            .expect("migration task completes")
            .expect("migration succeeds");
        assert_eq!(lock_state(&pool).await, (false, None));
        drop_test_schema(&admin, &schema).await;
    }

    #[tokio::test]
    async fn migrate_reclaims_stale_migrator_lock() {
        let Some((admin, pool, schema)) = test_pools().await else {
            return;
        };
        let mut connection = pool.acquire().await.expect("acquire migration connection");
        ensure_migration_tables(&mut connection)
            .await
            .expect("create migration tables");
        sqlx::query(
            "UPDATE brainid_changelog_lock_table SET locked = TRUE, lockgranted = CURRENT_TIMESTAMP, lockedby = 'brainid-migrator:stale' WHERE id = 1",
        )
        .execute(&mut *connection)
        .await
        .expect("seed stale migrator lock");
        drop(connection);
        migrate(&pool).await.expect("reclaim stale migrator lock");
        assert_eq!(lock_state(&pool).await, (false, None));
        drop_test_schema(&admin, &schema).await;
    }

    #[tokio::test]
    async fn migration_lock_times_out_for_external_owner() {
        let Some((admin, pool, schema)) = test_pools().await else {
            return;
        };
        let mut connection = pool.acquire().await.expect("acquire migration connection");
        ensure_migration_tables(&mut connection)
            .await
            .expect("create migration tables");
        hold_external_lock(&pool).await;
        let error = acquire_migration_lock(
            &mut connection,
            "brainid-migrator:test",
            Duration::from_millis(50),
        )
        .await
        .expect_err("external lock must time out");
        assert!(matches!(error, MigrationError::LockTimeout));
        drop(connection);
        drop_test_schema(&admin, &schema).await;
    }

    #[tokio::test]
    async fn migrate_releases_lock_when_changeset_fails() {
        let Some((admin, pool, schema)) = test_pools().await else {
            return;
        };
        let mut connection = pool.acquire().await.expect("acquire migration connection");
        ensure_migration_tables(&mut connection)
            .await
            .expect("create migration tables");
        sqlx::query("CREATE TABLE brainid_administrator (id_ VARCHAR(64) PRIMARY KEY)")
            .execute(&mut *connection)
            .await
            .expect("create conflicting table");
        drop(connection);
        let error = migrate(&pool)
            .await
            .expect_err("conflicting table must fail migration");
        assert!(matches!(error, MigrationError::Apply { .. }));
        assert_eq!(lock_state(&pool).await, (false, None));
        let applied: i64 = sqlx::query_scalar("SELECT COUNT(*) FROM brainid_changelog_table")
            .fetch_one(&pool)
            .await
            .expect("count applied changesets");
        assert_eq!(applied, 0);
        drop_test_schema(&admin, &schema).await;
    }

    #[tokio::test]
    async fn migrate_repairs_legacy_duplicate_users_before_unique_indexes() {
        let Some((admin, pool, schema)) = test_pools().await else {
            return;
        };
        let mut connection = pool.acquire().await.expect("acquire migration connection");
        ensure_migration_tables(&mut connection)
            .await
            .expect("create migration tables");
        let legacy: Vec<ChangeSet> = load_changesets()
            .expect("valid migrations")
            .into_iter()
            .filter(|changeset| !changeset.id.starts_with("1.5.1"))
            .collect();
        apply_migrations(&mut connection, &legacy)
            .await
            .expect("apply pre-1.5.1 migrations");
        let insert = "INSERT INTO brainid_user (id_, username_, password_, user_type, data_origin, email_, phone_, phone_area_code, is_deleted, last_auth_time, create_by, update_by) VALUES ($1, $2, 'hash', 'user', 'manual', $3, $4, $5, $6, $7::timestamp, 'test', 'test')";
        for (id, username, email, phone, area, deleted, last_auth) in [
            (
                "u-a1",
                "alice",
                Some("e1@example.com"),
                Some("111"),
                Some("86"),
                None,
                Some("2026-01-02 00:00:00"),
            ),
            (
                "u-a2",
                "alice",
                Some("e2@example.com"),
                Some("222"),
                Some("86"),
                None,
                Some("2026-01-01 00:00:00"),
            ),
            (
                "u-b1",
                "bob",
                Some("e1@example.com"),
                Some("333"),
                Some("86"),
                Some(false),
                Some("2026-01-01 00:00:00"),
            ),
            (
                "u-c1",
                "carol",
                Some("e3@example.com"),
                Some("111"),
                Some("86"),
                None,
                Some("2026-01-01 00:00:00"),
            ),
            ("u-d1", "alice", None, None, None, Some(true), None),
            (
                "u-e1",
                "dave",
                Some("e4@example.com"),
                Some("444"),
                Some("86"),
                None,
                Some("2026-01-01 00:00:00"),
            ),
            (
                "u-f1",
                "erin",
                Some("e5@example.com"),
                Some("444"),
                Some("86"),
                Some(false),
                Some("2026-01-01 00:00:00"),
            ),
        ] {
            sqlx::query(insert)
                .bind(id)
                .bind(username)
                .bind(email)
                .bind(phone)
                .bind(area)
                .bind(deleted)
                .bind(last_auth)
                .execute(&mut *connection)
                .await
                .expect("seed legacy user");
        }
        drop(connection);
        migrate(&pool)
            .await
            .expect("apply preflight and unique indexes");
        let nulls: i64 =
            sqlx::query_scalar("SELECT COUNT(*) FROM brainid_user WHERE is_deleted IS NULL")
                .fetch_one(&pool)
                .await
                .unwrap();
        assert_eq!(nulls, 0);
        let active: i64 =
            sqlx::query_scalar("SELECT COUNT(*) FROM brainid_user WHERE is_deleted = FALSE")
                .fetch_one(&pool)
                .await
                .unwrap();
        assert_eq!(active, 3);
        let duplicate_usernames: i64 = sqlx::query_scalar(
            "SELECT COUNT(*) FROM (SELECT username_ FROM brainid_user WHERE is_deleted IS NOT TRUE GROUP BY username_ HAVING COUNT(*) > 1) duplicates",
        )
        .fetch_one(&pool)
        .await
        .unwrap();
        assert_eq!(duplicate_usernames, 0);
        let duplicate_emails: i64 = sqlx::query_scalar(
            "SELECT COUNT(*) FROM (SELECT email_ FROM brainid_user WHERE is_deleted IS NOT TRUE AND email_ IS NOT NULL GROUP BY email_ HAVING COUNT(*) > 1) duplicates",
        )
        .fetch_one(&pool)
        .await
        .unwrap();
        assert_eq!(duplicate_emails, 0);
        let duplicate_phones: i64 = sqlx::query_scalar(
            "SELECT COUNT(*) FROM (SELECT phone_, phone_area_code FROM brainid_user WHERE is_deleted IS NOT TRUE AND phone_ IS NOT NULL GROUP BY phone_, phone_area_code HAVING COUNT(*) > 1) duplicates",
        )
        .fetch_one(&pool)
        .await
        .unwrap();
        assert_eq!(duplicate_phones, 0);
        let retired_username: String =
            sqlx::query_scalar("SELECT username_ FROM brainid_user WHERE id_ = 'u-a2'")
                .fetch_one(&pool)
                .await
                .unwrap();
        assert!(retired_username.starts_with("deleted:"));
        let legacy_deleted: bool =
            sqlx::query_scalar("SELECT is_deleted FROM brainid_user WHERE id_ = 'u-d1'")
                .fetch_one(&pool)
                .await
                .unwrap();
        assert!(legacy_deleted);
        drop_test_schema(&admin, &schema).await;
    }
}
