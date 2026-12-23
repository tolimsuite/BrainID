use std::collections::{BTreeMap, BTreeSet};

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
];

const MIGRATION_LOCK_KEY: i64 = 0x0042_5241_494e_4944;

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
    let result = apply_migrations(&mut connection, &changesets).await;
    let _ = sqlx::query("SELECT pg_advisory_unlock($1)")
        .bind(MIGRATION_LOCK_KEY)
        .execute(&mut *connection)
        .await;
    result
}

async fn apply_migrations(
    connection: &mut PgConnection,
    changesets: &[ChangeSet],
) -> Result<(), MigrationError> {
    sqlx::query(HISTORY_TABLE_DDL)
        .execute(&mut *connection)
        .await?;
    sqlx::query(LOCK_TABLE_DDL)
        .execute(&mut *connection)
        .await?;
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
        tracing::info!(changeset = %changeset.id, "applied database migration");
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
        assert_eq!(changesets.len(), 11);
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
    }
}
