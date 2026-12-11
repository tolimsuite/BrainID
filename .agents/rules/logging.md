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

- Resolve every message through the shared helper `cn.tolim.brainid.support.i18n.Messages`:
  `logger.info(Messages.get("log.<module>.<event>", args))`. Never pass a hardcoded sentence to
  a logger.
- Keep message patterns in the shared bundles with MessageFormat placeholders (`{0}`, `{1}`).
  Do not concatenate strings or call `toString()` to build a message.
- Build structured event detail with the project's logging helper; render operation, target, and
  outcome as key=value pairs.
- Pass the exception as the last argument. Do not embed stack traces in the message.
- Write one declarative line per event. No banners, separators, or multi-line messages.

## Internationalization

- Both language bundles must carry every log key: the Chinese default
  `brainid-communal/src/main/resources/i18n/messages.properties` and the English
  `messages_en.properties` in the same directory. The current request or JVM locale selects the
  text.
- Use the `log.<module>` key namespace; keep the English text in the `_en` bundle and a natural
  Chinese translation in the default bundle.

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

- Services include the shared logging defaults from the logging module in their logging
  configuration and reference the shared appenders instead of redefining the pattern.
- Keep the correlation fields in the logged pattern; do not redefine the pattern per service.
- Set the log directory through the documented system property or configuration key, and keep
  the default in one place.

## Prohibited

- `System.out`, `System.err`, and `printStackTrace`.
- Logging inside tight loops without sampling or aggregation.
- Logging request headers or cookies at INFO or below.