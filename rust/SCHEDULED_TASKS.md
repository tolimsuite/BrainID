# Scheduled maintenance tasks

Java starts five Spring `@Scheduled` tasks: four core user maintenance tasks defined as
`@Bean` methods in `brainid-auth`'s `SsoSecurityConfiguration`, and the communal MaxMind
update task registered as a `@Component`. This document records which of them the Rust apps
start, how the runtime matches Spring scheduling/`@Lock`, and what is still missing.

## Implemented runtime

- `crates/brainid-core/src/cron_expression.rs` is the Spring `CronExpression` port (six-field
  expressions, macros and the `L`/`W`/`#` Quartz extensions). It moved from
  `brainid-synchronizer`; `brainid_synchronizer::cron_expression` re-exports it unchanged.
- `crates/brainid-core/src/security/scheduler.rs` adds `ScheduledTask`, `ScheduledLock`,
  `ScheduledTaskRuntime` and `execute_once`. A task's next run is the first matching instant
  strictly after the current local time, exactly like Spring's cron trigger: nothing is run
  at application startup. After a run the loop recomputes the next match from the current
  time. Each run executes the synchronous task on a Tokio blocking thread; a returned error
  or panic is logged (`log.core.task.scheduled.failed`) and the loop continues on the next
  cron occurrence, matching Spring's default error handler.
- The scheduled method lock is the same `LockAspect` key derived for an HTTP route: with no
  method arguments Java serializes `[]`, so the key is
  `brainid:lock:keys` + `sha256(declaringType + "#" + methodName + "[]")` (no namespace; the
  Java prefix has no trailing colon). The lease is the `@Lock(time=...)` value — 50 seconds
  for `UserUnlockTask` and the annotation default 1800 seconds for the other three. The lease
  renews every third of its TTL and is released with the compare-and-delete script. All four
  tasks have `throwException = false`: when another instance holds the lock the tick is
  silently skipped, as `LockAspect` returns `null`.
- The scheduler stores only join handles; dropping `ScheduledTaskRuntime` aborts every loop.
  `apps/brainid-auth/src/main.rs` keeps it in the main scope alongside `axum::serve`.

## Scheduled tasks in brainid-auth

Java registers the four core task beans only in
`brainid-auth/.../configuration/SsoSecurityConfiguration.java`; `brainid-uc`, `brainid-mgt`
and `brainid-open-api` scan the same packages but do not define these beans. The Rust wiring
therefore lives only in `apps/brainid-auth/src/scheduled_tasks.rs`, called from `main` after
`build_state()`. It uses `PgSecurityTaskRepository` (`brainid_user`) and
`PgSettingRepository` (`brainid_setting`) over SQLx; reads happen when the tick runs, matching
Java's repository reads.

| Task | Spring cron | Lock lease | Effect |
| --- | --- | --- | --- |
| `UserUnlockTask.execute` | `0 */1 * * * ?` | 50 s | `UPDATE brainid_user SET status_='enabled' WHERE status_='locked' AND update_time < now - auto_unlock_time` |
| `UserExpireLockTask.execute` | `0 0 0 * * ?` | 1800 s | `UPDATE brainid_user SET status_='expired_locked' WHERE expire_date <= CURRENT_DATE AND status_ <> 'expired_locked'` |
| `PasswordExpireLockTask.execute` | `0 0 0 * * ?` | 1800 s | `UPDATE brainid_user SET status_='password_expired_locked' WHERE status_='expired_locked' AND last_update_password_time < now - password_valid_days` |
| `PasswordExpireWarnTask.execute` | `0 0 0 * * ?` | 1800 s | query enabled users with `last_update_password_time < now - password_valid_warn_before_days`, then publish `PASSWORD_SOON_EXPIRED_REMIND` mail/SMS with the remaining days |

All four queries add `COALESCE(is_deleted, false) = false`, the equivalent of the `@SoftDelete`
filter Hibernate applies to the Java repository methods. `UserUnlockTask` and the two password
tasks read their settings through `brainid_core::context` / the existing default tables, so an
absent setting falls back to the Java defaults (auto unlock 3 minutes, password valid 120
days, warn before 7 days). The warn task uses the RabbitMQ publishers built from
`RabbitMqPublisherFactory::mail_publisher_with_settings` / `sms_publisher_with_settings` when
RabbitMQ is configured; otherwise it uses the same unavailable publishers as the OTP fallback
(they return the Java `error.core.mail.not_configured` / SMS template-not-configured error if
a user has contact details).

Lock keys (SHA-256 of `declaringType#method[]`):

| Task | Lock key suffix |
| --- | --- |
| `UserUnlockTask` | `0253302bbfcbb64c8dec63177631317bc6a6cea0eaa853c2df5e733a4b3d60f6` |
| `UserExpireLockTask` | `7b98da80ea5f962e08d30ffa055898a5e5d3aaabac62db26074efe67ec2dfaaa` |
| `PasswordExpireLockTask` | `6a85126a364c76f15af98b14023b18f75c9e57716a3bd00989191ba5e9dacd87` |
| `PasswordExpireWarnTask` | `5562d9c958c830c8c19608458f25f28ba15b332d56dd08da4172d93112bc63ee` |

Each key is prefixed with `brainid:lock:keys` (no colon before the suffix, matching Java).

## Gating and test hooks

- `BRAINID_SCHEDULER_ENABLED` defaults to enabled. `false`, `0`, `no` or `off` skips spawning
  the scheduler entirely; `rust/scripts/verify-replays.sh` sets it to `false` so the
  time-dependent every-minute task cannot mutate replay fixtures while recorded HTTP cases
  run. `rust/scripts/e2e-scheduled-tasks.mjs` forces it to `true`.
- `BRAINID_SCHEDULER_CRON_OVERRIDE` (optional, default unset) replaces all four Spring cron
  expressions at startup. It is a verification hook used by the E2E script with
  `* * * * * *` so daily tasks can be observed without waiting for midnight; production
  deployments should leave it unset. Invalid expressions fail startup loudly, like Spring's
  cron parsing.
- The scheduler starts after `build_state`, without an initial database probe. If PostgreSQL is
  unavailable, each due tick logs the error and the next occurrence retries; Java would fail
  application-context startup instead (the existing Rust startup is lazy for the pool).

## Verification

- `cargo test -p brainid-core --lib security::scheduler` — 6 tests: Java lock keys, default/50 s
  lease selection, Spring cron next-run, cron loop continuing after an error, foreign lock
  skip and lock release with the fake Redis server.
- `cargo test -p brainid-auth --lib scheduled_tasks` — 3 tests: cron constants, lock keys, task
  definitions/lease wiring.
- `node rust/scripts/e2e-scheduled-tasks.mjs` — starts the Rust auth binary on port 1996 with
  `BRAINID_SCHEDULER_CRON_OVERRIDE='* * * * * *'` and Redis DB 13. It clones
  `brainid_user` and `brainid_setting` into a temporary `gap3_sched_e2e` Postgres schema and
  points the app's `SPRING_DATASOURCE_URL` `options=-c search_path=gap3_sched_e2e,public` at
  it, so shared tables are never touched. It holds the `UserUnlockTask` Redis key to prove
  the lock skip, then releases it and asserts the rows changed for `UserExpireLockTask`,
  `PasswordExpireLockTask` and `UserUnlockTask`, that the warn task logged start/finish, that
  locks were released and that no scheduled task failed; the schema and Redis keys are dropped
  at the end.
- Live cross-runtime check: while the Java auth app and the Rust auth app ran against the
  same Redis DB 9, `redis-cli -n 9 MONITOR` showed both acquiring the same key
  `brainid:lock:keys0253302bbfcbb64c8dec63177631317bc6a6cea0eaa853c2df5e733a4b3d60f6` for
  `UserUnlockTask` (Java `SET ... EX 50 NX`, Rust `SET ... NX PX 50000`), confirming the
  LockAspect key and 50-second lease and the cross-instance skip path.
- Final verification: `cargo fmt --all --check` pass; `cargo clippy --workspace --all-targets --
  -D warnings` pass; `cargo test --workspace` **1655 passed, 0 failed** (includes the other
  parallel work; `brainid-core` 176 and `brainid-auth` 201 lib + 5 main tests);
  `bash rust/scripts/verify-replays.sh` **314/314** (auth 12, uc 25, mgt 272, openapi 5);
  `node rust/scripts/e2e-scheduled-tasks.mjs` all checks passed.

## Remaining gaps

- `UpdateMaxmindTaskConfiguration.update` (`0 0 1 * * ?`, `@Lock(throwException=false)`, lock
  suffix `1ad6dec52be00bf18dd231341bae28af72e0441ba815328a3a938ba19998c3dc`) is not scheduled
  because Rust has no `MaxmindGeoLocationParserImpl` port (the MaxMind provider is a
  documented gap; `brainid-communal::geo` always falls back to ip2region). Once a MaxMind
  parser and its downloader exist, the same `ScheduledTask`/`ScheduledLock` runtime can register
  the task in all four apps (Java scans the communal `@Component`).
- Local middleware schema mismatch: the public `brainid_user.status_` column is
  `varchar(20)`, but the Java enum code `password_expired_locked` is 23 characters. Both
  Java's `PasswordExpireLockTask` update and the Rust port fail with `value too long for type
  character varying(20)` against that schema. This round did not change the shared schema;
  the E2E copies the tables into its temporary schema with `status_ varchar(64)` to exercise
  the Rust task path. The deployment/local schema needs that column widened for the password
  expiry lock state to be writable.
- Java `@Trace` puts a generated trace id into a thread-local for the scheduled method; the
  Rust task loop does not add that background trace correlation (HTTP logging keeps its own
  `brainid_support::trace` scope).
