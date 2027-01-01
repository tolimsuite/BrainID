# Internationalization Rules

These rules apply to backend messages and frontend locale resources.

- Backend exceptions, log messages, and validation messages are localized. Resolve text through
  `Messages` in `crates/brainid-support/src/i18n.rs` (`brainid_support::i18n::Messages`); never
  pass a hardcoded sentence to an error or a logger.
- Message bundles are Fluent files loaded through `fluent-bundle`:
  `crates/brainid-communal/assets/i18n/zh-CN/main.flt` (Chinese default) and
  `crates/brainid-communal/assets/i18n/en-US/main.flt` (English). Both must contain the same
  message identifiers; the `bundles_have_the_same_keys` test in `crates/brainid-support`
  enforces parity.
- Key namespaces: `error.<module>.…`, `log.<module>.…`, and `validation.<module>.…`, where
  `<module>` is `support`, `communal`, `core`, `mgt`, `uc`, `open_api`, `audit`,
  `synchronizer`, `authentication`, `auth`, `identity_source`, `application`, or `protocol`.
  Message keys stay dotted in Rust code and map to Fluent identifiers by replacing `.` with
  `-`; positional arguments use `{ $arg0 }`, `{ $arg1 }` placeholders.
- Validation failures use message keys of the form `{validation.<module>.<rule>}`, resolved from
  the same bundles.
- The locale comes from the `Locale-x122avmn` cookie, then `Accept-Language`, then Simplified
  Chinese (`Locale::resolve` in `brainid-support::i18n`, scoped to the request through
  `with_locale`).
- Frontend user-facing text and error messages use the `@brainid/site-i18n` locale resources in
  both `zh-CN` and `en-US`; do not hardcode display strings in components.
