# Database Rules

These rules apply to SQL, schema changes, table names, and Redis keys.

## PostgreSQL

- PostgreSQL is the only relational database.
- Use lower snake case for table and column names.
- Prefix every table with `brainid_`.
- Prefix indexes with `idx_` followed by the table name and column name.
- Do not use the legacy table prefixes.
- Use PostgreSQL syntax; do not copy MySQL backticks, `ENGINE`, `datetime`, `tinyint`, or `AUTO_INCREMENT`.

## Schema Changes

- All schema changes must be Liquibase changesets under
  `brainid-communal/brainid-communal-datasource/src/main/resources/db/changelog`.
- Do not add Flyway or any other migration tool.
- Do not apply DDL out of band. Shell scripts, container init directories and manual patches are not schema sources.
- The changelog master must remain a single entry point. New changes are appended as new changesets; never edit a changeset that may already have run.
- The consolidated baseline uses changeset id `1`. Existing databases are baselined automatically with
  `spring.liquibase.baseline-on-migrate=true`; new changesets use increasing numeric ids.
- Keep changeset SQL free of comments; Liquibase metadata lives in the YAML changelog.
- Every service that connects to PostgreSQL runs Liquibase against the same changelog; the Liquibase lock provides serialization.

## Redis

- Prefix every Redis key with `brainid:`.
- Do not use the legacy Redis prefixes.
- Keep key segments lower snake case.
