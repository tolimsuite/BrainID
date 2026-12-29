# Logging Rules

These rules apply whenever code writes a log statement.

## Levels

- ERROR: a failure that prevented the requested outcome and needs operator attention.
- WARN: a recoverable anomaly or a degraded path that still completes.
- INFO: security-relevant and lifecycle events such as login success and failure, token
  issuance and revocation, permission changes, startup, and shutdown.
- DEBUG: diagnostic detail, disabled by default, and never the only trace of a failure.
- Do not log expected control flow at WARN or ERROR.

## Format

- Resolve every message through the shared helper `brainid_support::i18n::Messages`, for example
  `tracing::info!("{}", Messages::get("log.<module>.<event>", &args))`. Never pass a hardcoded
  sentence to a logger.
- Keep message patterns in the shared Fluent bundles with Fluent placeholders (`{ $arg0 }`,
  `{ $arg1 }`). Do not concatenate strings to build a message.
- Build structured event detail with tracing fields; render operation, target, and outcome as
  key=value pairs.
- Record the error as a tracing field. Do not embed stack traces in the message.
- Write one declarative line per event. No banners, separators, or multi-line messages.

## Internationalization

- Both language bundles must carry every log key: the Chinese default
  `crates/brainid-communal/assets/i18n/zh-CN/main.flt` and the English
  `crates/brainid-communal/assets/i18n/en-US/main.flt`. The task-local request locale selects the
  text.
- Use the `log.<module>` key namespace; keep the English text in the `en-US` bundle and a natural
  Chinese translation in the `zh-CN` bundle.

## Content

- Never log secrets, tokens, passwords, session identifiers, full request or response bodies,
  or personal data that operations do not require.
- Log identifiers such as `traceId`, `subjectId`, and `tenantId` as structured correlation
  fields, not embedded in prose.
- Log a failure once, in the layer that handles it. Do not log and rethrow.
- Include what an operator needs to act: operation, target identifier, and outcome.

## Correlation

- Correlation fields come from the project's request context through the shared logging
  utilities.
- Keep the standard correlation keys in one place. Do not invent ad-hoc keys; extend the shared
  key definition instead.

## Configuration

- Services initialize `tracing_subscriber` with `EnvFilter` from `RUST_LOG` (default `info`).
- Keep the shared request trace id available through `brainid_support::trace`; do not invent a
  second correlation key.
- Keep logging configuration in one place rather than redefining the subscriber per service.

## Prohibited

- Standard-output/error printing (`println!`, `eprintln!`, `dbg!`) for diagnostics.
- Logging inside tight loops without sampling or aggregation.
- Logging request headers or cookies at INFO or below.
- Platform SDK core libraries printing to stdout/stderr or logging secrets, tokens, passwords,
  Form password fields, or full request/response bodies; let host applications own logging. Opt-in
  RabbitMQ consumers must not emit sensitive message payloads.