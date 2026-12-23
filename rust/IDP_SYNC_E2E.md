# Identity-source sync E2E (`e2e-idp-sync.mjs`)

This script validates the Rust identity-source synchronizer wiring end to end against
the local Docker middleware (PostgreSQL, Redis) and a fake Feishu provider HTTP server:

```sh
cargo build -p brainid-mgt
node rust/scripts/e2e-idp-sync.mjs
```

It uses port `1897` for the Rust mgt app and Redis database `10` (both overridable with
`BRAINID_E2E_IDP_SYNC_PORT` and `BRAINID_E2E_IDP_SYNC_REDIS_DB`) so it does not take the
shared app ports or the normal Redis replay database `9`. The fixture identity source uses
fixed ids/code and is removed by the script's `finally` block even on failure. Its
`basic_config` carries the Java `@class` metadata so the Java mgt app can still boot while
the fixture exists. The cleanup block removes the fixture rows from PostgreSQL, its audit
rows (`brainid_audit` and the `brainid-audit-*` Elasticsearch index) and the Redis lock/session
keys. Do not run it concurrently with another audit or identity-source E2E if that matters.

## What it exercises

1. Starts a local fake Feishu HTTP server (token, department children/detail, user list,
   user detail), a seeded Feishu identity source (enabled, configured, valid Spring job
   config) and a target root organization.
2. Starts `target/debug/brainid-mgt` with `BRAINID_IDENTITY_SOURCE_FEISHU_BASE_URL`
   pointed at the fake provider, waits for `/actuator/health` and for a Redis subscriber on
   `brainid-identity-source-event`.
3. Seeds a mgt admin session in Redis and calls `POST /identity_source/sync/execute/{id}`
   (CSRF header/cookie included), proving that the sync execute endpoint publishes the
   event, the Redis listener performs the locked manual sync, and the real SQL-backed
   department and user post-processors create the nested departments, users, memberships,
   sync histories and sync records (including `is_deleted` soft deletes on the next
   changed sync, update/delete histories, user membership moves, and root target mapping).
4. Sends encrypted Feishu events to the public `synchronizer/event_receive/{code}` endpoint:
   URL verification, bad-token 401, unknown-code 404, user add/modify/remove and department
   create/modify/remove. It verifies created/updated/soft-deleted rows, membership and access
   policy cleanup (keeping Java's quirk that user-leave does not clean app access policies),
   and event record rows.
5. Verifies the Redis lock: holding `brainid:lock:keys:{id}` makes a published SYNC a no-op;
   releasing it allows the next sync and the key is gone afterwards.
6. Updates the source job config to the next minute, publishes REGISTER, and waits for a
   sync history row with `trigger_type='job'` from the scheduled cron task.

The fake provider records every request path; the script checks that token and department
endpoints were actually used. It exits non-zero on the first failed check and prints the
tail of the mgt process log on failure.

## Coverage limits

- Rust-only E2E: Java has compile-time provider domains, so a live Java-vs-Rust compare
  cannot use the fake server. The assertions mirror the Java post-processor semantics.
- The fake provider does not implement avatars, so the avatar download/storage path and
  welcome-mail delivery are not exercised here (they are unit-tested with fakes in
  `brainid-synchronizer`).
- The cron check waits for the next minute boundary (up to about 90 seconds).
