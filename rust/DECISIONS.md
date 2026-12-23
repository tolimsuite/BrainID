# BrainID Rust rewrite decisions

## D1 — Workspace layout (2026-12-22)

The Rust workspace is the repository-root Cargo workspace. Its members are exactly the tree the user supplied: 30 crates under crates/ and 4 apps under apps/. Crate names equal their directory names. The original Java modules remain in place as the recording original and are not modified by the port.

## D2 — Application stack (2026-12-22)

axum 0.8 on tokio for HTTP; sqlx for PostgreSQL using the existing Liquibase-managed schema; redis for sessions/caches; lapin for RabbitMQ; argon2 + aes-gcm + jsonwebtoken for credential and token cryptography; tracing for logs. Dependency versions are declared once in [workspace.dependencies].

## D3 — Shared conventions (2026-12-22)

Success bodies use ApiRestResult<T> from brainid-support. Errors carry a stable code and an HTTP status via BrainIdException and map to one boundary handler per app. Messages are resolved from the existing property bundles with a task-local locale. camelCase serde is the default for the external JSON contract.

## D4 — Equivalence evidence (2026-12-22)

Verification is code-based: Rust unit tests under `apps/` and `crates/` run by `cargo test --workspace`, plus the scripted HTTP and browser end-to-end checks under `rust/scripts/` and the Playwright suite in `brainid-web/`. The temporary HTTP record/replay scaffolding used during the backend rewrite has been removed.

## D5 — Legacy password verification facade

Spring Security's DelegatingPasswordEncoder in Java accepts legacy `{bcrypt}` and `{pbkdf2}` hashes besides Argon2. The shared `brainid_support::security::password` module exposes `verify_bcrypt` (bcrypt 0.19, the maintained RustCrypto-compatible crate) and `verify_pbkdf2` (PBKDF2-HMAC-SHA256, 16-byte salt, 310000 iterations, 32-byte digest, hex salt+hash, matching `Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8()`). The dependency is declared once in [workspace.dependencies]; the auth, mgt and uc password encoders delegate to this facade.

## D6 — RabbitMQ AMQP transport (2026-12-22)

`brainid-rabbitmq` now depends on the workspace-declared `lapin` 2.x client (and workspace `tokio`/`urlencoding`) to implement the previously trait-only `RabbitTemplate`. Because the transport trait is synchronous while applications run on Tokio, `AmqpRabbitTemplate` owns a dedicated named thread with a current-thread Tokio runtime and a command channel; callers block on a bounded reply channel and never create a runtime inside an async caller. The transport lazily connects, declares the durable `brainid.events` topic exchange and uses publisher confirms with bounded timeouts. Connection settings come from `BRAINID_RABBITMQ_HOST/PORT/USERNAME/PASSWORD/VIRTUALHOST` (defaults localhost:5672, brainid/brainid, vhost `/`); if none is configured the publisher factory returns `None` and the apps keep the previous unavailable/log-only publishers.

## D7 — SMTP mail delivery (2026-12-23)

Mail provider SMTP delivery uses the workspace-declared `lettre` 0.11 crate (sync `SmtpTransport`, `rustls-tls`, `builder`, no connection pool), because it provides SMTP envelope/TLS/authentication handling and RFC 2047/transfer-encoding support without pulling native TLS. Java mail provider configs are parsed by `brainid_communal::message::mail::MailProviderConfig`; the secret is decrypted with `security.aes_secret` using the shared AES-GCM helper. A consumed `MailMsgEvent` renders embedded Java `MailType` HTML (or a custom `brainid_mail_template` row from the DB) with `${}` parameters, sends HTML mail (From address = SMTP username, personal name = rendered sender), retries transient SMTP 4xx responses using `brainid.message.mail.*` equivalents, and records each outcome in `brainid_mail_send_record`. Auth/UC/MGT register the delivery on their RabbitMQ consumer handlers only when `BRAINID_RABBITMQ_*` is configured; the MGT `mail_provider/test` route uses RabbitMQ when configured and otherwise sends directly through the same path.

## D8 — Rust-owned i18n and template resources (2026-12-23)

Rust source must not include files from the Java modules. The resources the Rust code uses are copied verbatim into crate-owned trees: `crates/brainid-communal/resources/{i18n,mail,sms,ip2region}` and `crates/brainid-support/resources/dictionaries/10k-most-common.txt`. Rust code addresses them relative to its own crate (`../../resources/...` or `../../brainid-communal/resources/i18n/...`). No `src/main/resources` path remains in `crates/` or `apps/`. The Java original keeps its own copies for recording/tests.

## D9 — Rust-owned database bootstrap (2026-12-23)

The startup runner and initializers are gone, but the PostgreSQL schema is still managed by Liquibase XML changelogs. The nine original changelog files (1.1.0 through 1.5.0) live under `migrations/db/` with the original `db/...` logical paths, the original changeset ids/authors and the original tracking tables `brainid_changelog_table` / `brainid_changelog_lock_table`, so a database migrated by the former Java application matches its recorded changesets. `rust/scripts/bootstrap-db.sh` runs `liquibase update` (the `liquibase` CLI if installed, otherwise the official `liquibase/liquibase` Docker image; it supplies a PostgreSQL JDBC driver from `BRAINID_PG_JDBC_JAR` or a Maven Central download cached under `~/.cache/brainid`), then inserts missing baseline data from `rust/db/seed.sql` in one transaction. The seed covers the root organization and `parsonbyte` membership, the three default app groups, `geoip.config`, `security.aes_secret`, and the `parsonbyte` administrator (fixed recorded id, `need_change_password=true`, Argon2id hash from `BRAINID_BOOTSTRAP_ADMIN_PASSWORD`/`BRAINID_E2E_ADMIN_PASSWORD`). It never overwrites an existing administrator or setting. When `security.aes_secret` is missing the script generates a fresh random 32-byte base64 key (override: `BRAINID_BOOTSTRAP_AES_SECRET`), mirroring the former initializer. Applications do not migrate or seed at startup; CI and operators run the script before first start. Future schema changes are new Liquibase changelogs included from `migrations/db/brainid-changelog-master.xml`; applied changesets must never be edited. The short-lived `rust/db/schema.sql` snapshot was removed.
