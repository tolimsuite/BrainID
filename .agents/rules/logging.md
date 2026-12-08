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

- Use parameterized messages with `{}` placeholders. Do not concatenate strings or call
  `toString()` to build a message.
- Build structured event detail with `LogFields` from the logger module; render operation,
  target, and outcome as key=value pairs.
- Pass the exception as the last argument. Do not embed stack traces in the message.
- Write one English, declarative line per event. No banners, separators, or multi-line
  messages.

## Content

- Never log secrets, tokens, passwords, session identifiers, full request or response bodies,
  or personal data that operations do not require.
- Log identifiers such as `traceId`, `subjectId`, and `tenantId` as structured MDC fields, not
  embedded in prose.
- Log a failure once, in the layer that handles it. Do not log and rethrow.
- Include what an operator needs to act: operation, target identifier, and outcome.

## MDC

- Correlation fields come from `RequestContext` through the logger module
  (`cn.tolim.brainid.communal.logger.mdc`).
- The standard keys are `traceId`, `clientIp`, `subjectId`, and `tenantId`.
- Do not invent ad-hoc MDC keys; extend `MdcKeys` in the logger module instead.

## Configuration

- Services include the shared defaults from the logger module with
  `<include resource="cn/tolim/brainid/communal/logger/logback-defaults.xml"/>` in their
  `logback-spring.xml`, then reference the `BRAINID_CONSOLE` and `BRAINID_FILE` appenders.
- Keep the correlation fields in the logged pattern; do not redefine the pattern per service.
- Set the log directory through the `brainid.log.dir` system property; it defaults to
  `build/logs`.

## Prohibited

- `System.out`, `System.err`, and `printStackTrace`.
- Logging inside tight loops without sampling or aggregation.
- Logging request headers or cookies at INFO or below.