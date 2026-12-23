# Database migrations

The PostgreSQL schema is managed by Liquibase XML changelogs in this directory.

- `db/brainid-changelog-master.xml` — the master changelog included from the bootstrap script; it includes the versioned changelogs in order.
- `db/<version>-changelog.xml` — forward-only changesets. The current files cover `1.1.0` through `1.5.0`.

Run the migration script (it executes `liquibase update` only):

```bash
bash scripts/bootstrap-db.sh
```

To invoke Liquibase directly, use `--search-path=migrations` and `--changelog-file=db/brainid-changelog-master.xml`,
with `--database-changelog-table-name=brainid_changelog_table` and
`--database-changelog-lock-table-name=brainid_changelog_lock_table`.
The `db/...` logical paths and those table names match the history written by the former legacy application.

To change the schema, add a new `<version>-changelog.xml`, include it at the end of
`db/brainid-changelog-master.xml`, and never edit a changeset that may already have run.
See [`docs/DB_BOOTSTRAP.md`](../docs/DB_BOOTSTRAP.md) for migrations and the first-start initialization contract.