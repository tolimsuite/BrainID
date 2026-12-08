# Data and Storage Rules

These rules apply to schemas, migrations, storage names, and cache keys.

## Allowed Stores

- PostgreSQL is the only relational database. Do not introduce MySQL, MariaDB, Oracle, SQL
  Server, MongoDB, or any other database.
- Redis is the only cache and session store. Do not add another database, document store, or
  key-value store without an explicit rule change.
- Use PostgreSQL native syntax and types; do not copy MySQL backticks, `ENGINE` clauses,
  `datetime`, `tinyint`, or `AUTO_INCREMENT` idioms.

## Schema Changes

- Liquibase is the only schema migration tool. Do not add Flyway or another migration tool.
- Changelogs must be written in Liquibase YAML format. Do not create `.sql` or `.xml` migration
  files, and do not reference external SQL through `sqlFile` includes.
- All Liquibase files live under the repository-root `db/` directory. Shell scripts, container
  init directories, and manual patches are not schema sources.
- Keep one master changelog as the single entry point; append new changesets as new,
  forward-only files. Never edit a changeset that may already have run.
- Changesets must be reviewable and deterministic, and safe to run against a populated
  database.
- Do not add comments to changelog files; let the changeset ids and YAML keys speak.
- Destructive changes — dropping tables or columns, rewriting data, narrowing types — require
  an explicit plan and an approved backup or rollback path in the change description.

## Naming

- Use lower snake case for table names, column names, keys, and key segments.
- Use plural nouns for tables and the `brainid_` prefix for every table.
- The Spring Authorization Server JDBC persistence tables (`oauth2_authorization` and
  `oauth2_authorization_consent`) are the only exception: the library hardcodes these names.
  Keep them in the same Liquibase master changelog and do not use the exception for any other
  table.
- Name indexes and constraints consistently: `idx_` for indexes, `uq_` for unique constraints,
  `fk_` for foreign keys, followed by table and column names.

## Modeling

- Enforce referential integrity with foreign keys and index every foreign key column.
- Add an index per real query pattern, not speculatively.
- Store timestamps as `timestamptz` in UTC; do not store dates or times as strings or epoch
  integers.
- Functions, triggers, and stored procedures require an explicit decision; prefer application
  code.

## Redis

- Prefix every key with `brainid:`, followed by the service and entity, for example
  `brainid:sso:session:{id}`.
- Keep key segments lower snake case; include the payload schema version in the key when the
  shape can change.
- Give every key an explicit time-to-live. Persistent state belongs in PostgreSQL, not Redis.
- Sessions follow `satoken.md` and use the Redis-backed `SaTokenDao` in production.

## Review

- Confirm the change uses only PostgreSQL and Redis.
- Confirm every schema change is a Liquibase YAML changeset under `db/`, with no `.sql` or
  `.xml` files involved.
- Confirm names, keys, indexes, and TTLs follow the conventions above.
- Confirm destructive changes carry a rollback or backup plan.