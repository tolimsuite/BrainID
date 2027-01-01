# Database migrations

The PostgreSQL schema is managed by Liquibase XML changelogs in this directory.

- `db/brainid-changelog-master.xml` — the master changelog included from the bootstrap script; it includes the versioned changelogs in order.
- `db/<version>-changelog.xml` — forward-only changesets. The current files cover `1.1.0` through `1.13.1`.

All four BrainID services apply pending changesets automatically at startup through
`brainid_core::migrations`. The Rust migrator embeds these XML files, acquires a PostgreSQL
advisory lock, and records applied changesets in `brainid_changelog_table` using the same
`db/...` paths and table names as Liquibase. It does not need Java or Liquibase at runtime.

`scripts/bootstrap-db.sh` remains an optional way to pre-apply the same changelogs from a
checkout (it executes `liquibase update` only). To invoke Liquibase directly, use
`--search-path=migrations` and `--changelog-file=db/brainid-changelog-master.xml`, with
`--database-changelog-table-name=brainid_changelog_table` and
`--database-changelog-lock-table-name=brainid_changelog_lock_table`.
The `db/...` logical paths and those table names match the history written by the former legacy application.

To change the schema, add a new `<version>-changelog.xml`, include it at the end of
`db/brainid-changelog-master.xml`, and never edit a changeset that may already have run.
