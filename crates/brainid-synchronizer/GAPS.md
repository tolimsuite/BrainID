# Identity-source sync: post-processors, event receive and scheduled tasks

Round 17 gap `gap-idp-sync` wires the Rust identity-source synchronizer the same way
the Java `brainid-synchronizer` library is wired into `brainid-mgt`.

## Implemented

- `crates/brainid-synchronizer/src/redis_lock.rs` — `RedisSyncLock` implements the
  registry lock contract with `SET NX PX`, a UUID token, renewal at one third of the
  lease, compare-and-DEL release and compare-and-PEXPIRE renewal Lua scripts. The task
  lease is 30 s and is released after a manual or job sync; a held lock skips the run.
- `crates/brainid-synchronizer/src/cron_scheduler.rs` — `spring_schedule` parses 6-field
  Spring expressions and `CronSyncTaskScheduler` runs registered `SyncTask`s in local
  time. Adding an existing task id replaces the previous trigger; removing aborts it.
  `cron_expression.rs` is a direct port of Spring Framework 7.1's
  `CronExpression`/`CronField`/`BitsCronField`/`QuartzCronField`/`CompositeCronField`:
  full six-field syntax with names and ranges/lists/steps, `?`, `L`, `L-n`, `LW`, `nW`
  (weekday-nearest incl. the `1W` month-boundary rule) and `dL`/`d#n` day-of-week
  expressions, mixed plain/Quartz lists, and `@yearly`/`@monthly`/`@weekly`/`@daily`/
  `@hourly` macros. It matches Java's `CronExpression.next` at whole-second resolution
  (`next_after`). The `cron` crate dependency was removed from this crate.
- `crates/brainid-synchronizer/src/event_listener.rs` — `listen_for_identity_source_events`
  subscribes to `brainid-identity-source-event` and feeds payloads through
  `IdentitySourceEventListenerRunner` (`REGISTER`/`DESTROY`/`SYNC`), reconnecting after
  a closed connection or Redis error and logging through `log.identity_source.event.process_failed`.
  Each message is dispatched on its own Tokio task (`dispatch_detached`) like Spring Data
  Redis's `RedisMessageListenerContainer` task executor, so a slow manual sync does not
  delay later REGISTER/DESTROY/SYNC events.
- `UserSessionTerminator` is async; the mgt implementation expires auth sessions (with
  the RabbitMQ session-revoked notifier when configured) and mgt sessions on user deletion.
- `apps/brainid-mgt/src/repository/identity_source_sync.rs` — SQL store implementing
  `IdentitySourceRepository`, `UserRepository`, `UserDetailRepository`,
  `OrganizationRepository`, `OrganizationMemberRepository`, `UserGroupMemberRepository`,
  `AppAccessPolicyRepository`, `IdentitySourceSyncHistoryRepository`,
  `IdentitySourceSyncRecordRepository`, `IdentitySourceEventRecordRepository` and
  `TransactionManager`. Reads filter `is_deleted`; deletes use `is_deleted = TRUE` like
  Hibernate `@SoftDelete`; user batch insert/update follow Java's customized JDBC column
  lists. A task-id keyed registry lets repository methods on the processing task join the
  transaction opened with `begin()`, and commit/rollback (including a failed commit) always
  clear the scope so failure histories are written on the pool.
- `apps/brainid-mgt/src/services/identity_source_sync.rs` — adapters for the Java
  collaborators: Spring-compatible Argon2 encoder, storage setting upload, RabbitMQ mail
  publisher (logging fallback when RabbitMQ is not configured), session terminators; builds
  `DefaultIdentitySourceUserPostProcessor`, `DefaultIdentitySourceDeptPostProcessor` and
  `DefaultIdentitySourceEventPostProcessor`; `IdentitySourceSyncRuntime` starts the
  `IdentitySourceBeanRegistry`, registers all configured+enabled sources/tasks, and spawns
  the Redis listener.
- `apps/brainid-mgt/src/handlers/identity_source.rs` — the public event receive endpoint
  now looks the provider source up in the `IdentitySourceBeanRegistry` (shared through
  `AppState.identity_sources`, populated at startup by `IdentitySourceSyncRuntime::start`)
  like Java's `ApplicationContext.getBean(...)`: the registered bean keeps its provider
  client and token caches across requests, and a missing bean returns
  `identity_source_not_exist` (500) instead of silently building a new source.
  `sync/execute` still publishes the `SYNC` Redis event (Java behavior); the listener
  performs the locked manual sync through the registered source.
- `apps/brainid-mgt/src/main.rs` — starts the sync runtime and spawns the listener after the
  app state is built. Startup failure is logged without preventing the HTTP server from
  listening.
- `brainid-identity-source-dingtalk` / `-feishu` constants accept optional
  `BRAINID_IDENTITY_SOURCE_DINGTALK_BASE_URL` / `BRAINID_IDENTITY_SOURCE_FEISHU_BASE_URL`
  overrides (defaults are the Java domains) so E2E can point clients at a local fake provider.
- Processor-created timestamps now use local time (`chrono::Local`), matching Java JPA
  auditing (`LocalDateTime.now()`) instead of UTC-naive values.

## Verification

- `cargo test -p brainid-synchronizer` — 61 tests (Spring cron parser incl. L/W/# and
  Java-verified edge cases, scheduler execution, lock renewal delay, registry source
  lookup) and `cargo test -p brainid-identity-source-core` (event listener concurrency);
  `cargo test --workspace` is 1626 passed, 0 failed, fmt and clippy clean.
- `node rust/scripts/e2e-idp-sync.mjs` — all checks pass after the registry/lookup and
  concurrent-listener changes; see `rust/IDP_SYNC_E2E.md`.
- `bash rust/scripts/verify-replays.sh` — 314/314 recorded cases still pass after the
  @Lock middleware was added to the mgt/uc/open-api routers.
- Existing `rust-anything` app replay cases remain valid because the new runtime starts in
  parallel with the HTTP server and does not change recorded response bodies.

## Known residual limits

- The Java registry's task id inconsistency is preserved: tasks are added under the
  bean name but `destroy` asks the scheduler to remove the entity id. A previously scheduled
  task is therefore only replaced when the source is registered again (same bean name);
  disable/delete before re-register/restart does not abort an already scheduled task, as in
  Java.
- Startup (`IdentitySourceSyncRuntime::start`) failure (for example an enabled, configured
  source with an invalid job config) is logged and the HTTP server still serves; Java would
  fail application-context startup.
- The event receive endpoint resolves the source at request time from the registry. As in
  Java, an enabled/configured source that was never registered (e.g. its row was created
  by SQL after startup without a REGISTER event) yields `identity_source_not_exist`.
- The four core `@Scheduled` tasks now run from the Rust auth app with the Spring cron parser
  (`brainid_core::cron_expression`, re-exported here), the shared `@Lock` keys/leases and
  Postgres repositories; `UpdateMaxmindTaskConfiguration` stays unscheduled because Rust has
  no MaxMind provider port. See `rust/SCHEDULED_TASKS.md`. The controller-level `@Lock`
  aspect is implemented in `brainid-core::lock` and wired in mgt, uc and open-api; see
  `apps/brainid-mgt/PORT_COVERAGE.md`.
- Live DingTalk/Feishu cloud endpoints are not exercised; E2E uses a fake provider through
  the optional base URL overrides. Java cannot be pointed at the fake provider because its
  domains are compile-time constants, so this flow is verified Rust-only against the Java
  source semantics.
- Avatar download/storage uses the stored `storage_provider` setting (NoneStorage errors are
  logged and the user is still created); welcome mail uses the RabbitMQ publisher when
  configured, otherwise a logging publisher. Neither was exercised against a real object
  store/SMTP server in this gap's E2E.
- Sync history/event row `create_time`/`start_time`/`end_time` are written in the process
  local zone now; Spring Session/JPA bulk-delete audit columns (update_by/update_time on
  soft delete) are not changed, mirroring Hibernate's bulk soft delete.
