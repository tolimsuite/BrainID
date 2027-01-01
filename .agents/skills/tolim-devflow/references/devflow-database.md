---
name: devflow-database
description: devflow methodology stage 10 — database design and changes. Trigger when data models/table structures/relationships/enums need to be designed, or schema changes, table creation, or migrations need to be executed, or when the user says "database design", "create tables", "data model", "schema", "table structure", or "migration". Outputs modeling methods from domain model to data model, a change SOP, and audit-trail design principles. General methodology, not bound to a specific database or ORM.
version: 1.0.0
---

# devflow Database Design and Changes

## Positioning
Solidifies the roles, entities, and state machines in the product definition into a data model, and defines a schema-change discipline that "changes schema without breaking production". The database is the foundation of the business; poor design or uncontrolled changes are extremely costly. This skill is language/database-agnostic and focuses on modeling methods and change discipline.

## When to Use
- Designing the data model for the first time on a new project
- Adding tables/columns for a new feature
- Executing schema changes or migrations
- Troubleshooting data-layer errors

## Deliverables
A data model design (entities/fields/relationships/enums/indexes) + a schema change SOP, expressed in the project's ORM/DDL.

## Execution Steps

### 1. From Domain Model to Data Model
- Identify core entities (nouns) and relationships (one-to-one/one-to-many/many-to-many) from the PRD/product definition.
- Define fields, types, and constraints (not null/unique/default/length) for each entity.
- Solidify business states as enums; avoid magic strings.
- Use junction tables for many-to-many relationships; specify cascade policies for foreign keys explicitly.

### 2. Modeling Principles
- **Normalization vs. denormalization trade-off**: default to normalization to reduce redundancy; denormalize locally only with a clear performance need and state the reason.
- **Indexes**: index high-frequency query conditions, foreign keys, and sort fields; do not over-index (write amplification).
- **Primary key strategy**: unified (auto-increment/UUID/snowflake), considering distribution and exposure risk.
- **Time fields**: most tables carry createdAt/updatedAt; soft delete on demand.
- **Audit/trail tables**: when tamper-evident logs are needed, design append-only tables — **creation time only, no update time, insert-only, never modified or deleted**, which is the physical guarantee of auditing.

### 3. Schema Change SOP (Key Discipline)
1. Change the schema definition (ORM schema / DDL).
2. Generate types/clients (if using an ORM with code generation, such as Prisma) — keep TS/code types in sync with the new schema.
3. Apply the change to the database (migrate / db push). **Red line**: generating types without creating tables → runtime "table does not exist"; creating tables without generating types → build-time type errors. Both steps are required.
4. Verify locally before going to production.
5. **Production change order**: back up first → generate/migrate → then build and deploy. Breaking changes (dropping columns/changing types) must be stepwise and reversible; avoid dropping data outright.
6. Keep migration scripts under version control and replayable.

### 4. Data Access Conventions
- Centralize data access (ORM/Repository layer); upper layers do not write raw SQL (except with a clear performance optimization that is properly encapsulated).
- Wrap multi-step write operations in transactions to guarantee consistency.
- Scope/paginate queries first to avoid full table scans.
- Store sensitive fields (passwords, etc.) encrypted/hashed, never plaintext.

### 5. Seed and Initialization
- Provide a seed script to initialize baseline data (roles, configuration, administrator accounts).
- Seed depends on tables already existing, so in the SOP "create tables" must come before "seed".

## Handoff
- → devflow-backend-dev: the data access layer directly consumes this stage's model.
- → devflow-testing: audit-trail tables, constraints, and transactions are test verification points.
- → devflow-deployment: schema change ordering is incorporated into the deployment flow.
- Upstream dependencies: devflow-product-definition / devflow-architecture / devflow-tech-stack.

## Key Pitfalls
- Generating types without creating tables (or vice versa) → build errors or runtime "table does not exist".
- Running breaking migrations on production without a backup → irreversible data loss.
- Using magic strings instead of enums for states → dirty data, hard to maintain.
- Adding updatable fields to audit tables → breaks tamper-evidence.
- Missing indexes → query collapse as data grows.

## Verification
- The model covers all core entities and relationships, with complete field constraints.
- The change SOP runs end to end: change schema → generate → migrate → seed with no errors.
- High-frequency queries are indexed; audit tables are append-only; sensitive fields are encrypted.
