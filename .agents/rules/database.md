# Database Rules

These rules apply to SQL, schema changes, table names, and Redis keys.

## PostgreSQL

- PostgreSQL is the only relational database.
- Use lower snake case for table and column names.
- Prefix every table with `brainid_`.
- Prefix indexes with `idx_` followed by the table name and column name.
- Do not use the legacy table prefixes.
- Use PostgreSQL syntax; do not copy MySQL backticks, `ENGINE`, `datetime`, `tinyint`, or `AUTO_INCREMENT`.
- The database schema is provisioned externally; do not add Flyway migrations to this repository.

## Redis

- Prefix every Redis key with `brainid:`.
- Do not use the legacy Redis prefixes.
- Keep key segments lower snake case.
