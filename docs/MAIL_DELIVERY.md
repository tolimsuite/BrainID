# Mail delivery (round 14)

## What is wired

- `brainid-communal::message::mail::MailProviderConfig` mirrors the legacy model
  (`provider`, `smtpUrl`, `port`, `safetyType`, `username`, `secret`, `language`) and its
  validation validation keys. The MGT app now reuses this type.
- `brainid-core::message::mail::SmtpMailProviderSend` sends HTML mail through
  `lettre` 0.11.26 (sync SMTP transport, no connection pool, rustls TLS):
  the envelope/From address is the configured SMTP username, the personal name is the
  rendered sender (for example `System account`), the recipient is the event receiver and
  the body is sent as `text/html`. `MailSafetyType::ssl` uses implicit TLS (legacy's SSL
  socket factory on port 465); `none` uses plain SMTP, like the legacy provider.
  Credentials are always supplied when the stored config has them.
- `RetryingMailProviderSend` mirrors `DefaultMailProviderSendImpl`: transient SMTP 4xx
  responses are retried up to `maxAttempts` (default 3) with `retryBackoffMillis * attempt`
  (default 1000 ms) backoff; 5xx responses and connection/build errors are not retried.
- `brainid-core::message::mail::deliver_mail_event` reads the stored provider config from
  `brainid_setting` (`message.setting.email_provider`), decrypts its secret with
  `security.aes_secret` (the same AES-GCM helper the MGT save endpoint uses), loads a custom
  `brainid_mail_template` row when one exists, renders the subject and content, sends the
  mail and always records a `brainid_mail_send_record` row (`success`, sender, unrendered
  subject/content template, provider, receiver, type, send time).
- Rendering matches `MailMsgEventPublish`/`MailMsgEventListener`: default subject, sender
  and embedded HTML content come from the `MailType` language resources (comments stripped,
  stored custom content HTML-unescaped), `client_name`, `client_description`, `user_email`,
  `time`, `expire_time`, `verify_code` and the other event parameters replace `${name}`
  placeholders, and the `test` parameter is appended to the subject. A missing parameter
  fails the delivery and records `success = false`.
- `RabbitMqConsumerHandler` has `with_mail_delivery(...)`: a decoded `MailMsgEvent` is passed
  to `MailMessageDelivery`; failures propagate to the consumer runtime so the message is
  rejected and handled by the existing dead-letter/retry topology. Without a registered mail
  delivery the old decode-and-log behaviour is kept (unit-test compatibility). Auth, UC and
  MGT register `DatabaseMailDelivery` when `BRAINID_RABBITMQ_*` is configured. Because the
  consumer handler is synchronous, `DatabaseMailDelivery` dispatches the async delivery onto
  the application Tokio runtime captured at construction and blocks the consumer thread until
  it completes (falling back to a dedicated current-thread runtime when no handle exists), then
  pauses `sendIntervalMillis` (default 250 ms) like the legacy listener.
- A missing provider config at consume time behaves like legacy's `MailNoneProviderSend`: the
  send is a no-op success with a null provider in the record. The MGT
  `GET /apis/brainid.tolim.cn/v1/setting/message/mail_provider/test` endpoint now validates
  as before, then returns the legacy `error.core.mail.not_configured` BrainIdException when no
  provider is stored; otherwise it builds the legacy test parameters (random 6-character
  `verify_code` for `update_password`/`update_bind_mail`/`reset_password`, `test=(TEST)`,
  `expire_days=3`, `verify_link=<uc public base URL>`), resolves the configured language,
  publishes the event to RabbitMQ when configured, and otherwise sends it directly through
  the SMTP delivery path.

## Configuration

- The mail provider is managed by the existing MGT `mail_provider/save|config|disable` routes;
  its secret is encrypted with `security.aes_secret` and stored in
  `message.setting.email_provider`.
- `MailSendProperties::from_env` accepts legacy-relaxed environment names
  `BRAINID_MESSAGE_MAIL_SENDINTERVALMILLIS` / `..._SEND_INTERVAL_MILLIS` (default 250),
  `BRAINID_MESSAGE_MAIL_MAXATTEMPTS` / `..._MAX_ATTEMPTS` (default 3) and
  `BRAINID_MESSAGE_MAIL_RETRYBACKOFFMILLIS` / `..._RETRY_BACKOFF_MILLIS` (default 1000).
- Without any `BRAINID_RABBITMQ_*` setting no consumer runtime is started, so replays and the
  normal test suite make no broker connection or mail attempt.

## Tests

- `crates/brainid-core/src/message/mail.rs` has an in-process SMTP sink built on
  `tokio::net::TcpListener` (EHLO/STARTTLS-less plain SMTP with AUTH PLAIN, MAIL FROM, RCPT TO,
  DATA). Tests assert the SMTP envelope (`MAIL FROM:<username>`, `RCPT TO:<receiver>`),
  `From`/`To`/`Subject`/`Content-Type` headers, the decoded HTML body with rendered
  parameters, send-record success/provider fields, retry after a 451 response, no retry on a
  550 response, retry exhaustion after `maxAttempts`, and the missing-config no-op record.
- Pure tests cover default English/Chinese template rendering, custom template override with
  HTML unescape, the `(TEST)` subject suffix, missing-parameter failure, the legacy test
  parameters and common event parameters. `brainid-communal` tests cover the config model and
  validation keys; `brainid-mgt` tests cover the test-event builder; `brainid-core` RabbitMQ
  tests cover mail dispatch/failure propagation through `RabbitMqConsumerHandler`.

## Remaining gaps

- Custom mail templates are read from `brainid_mail_template` (source of truth) rather than the
  legacy legacy Cache Redis entry, because the legacy listener's cache key/serializer pair does not
  match the legacy Cache layout it writes.
- The Rust renderer supports `${key}` variables and the `?html`/`?c`/`?string` builtins, not
  the full FreeMarker syntax (conditionals, loops, macros, other builtins).
- Lettre always sends AUTH when credentials are configured and the server advertises it; legacy
  skips AUTH when the server does not advertise the extension instead of failing.
- SMTP is sent without a connection pool (one connection per send, matching legacy's default
  transport-per-send behaviour).
- `RabbitMqMailPublisher` still fixes the outgoing language to `zh` and does not check the mail
  provider config at publish time (auth OTP with RabbitMQ configured can still publish without
  a stored provider, which the consumer then treats as a no-op); the open-api app still has no
  consumer wiring. SMS provider delivery is implemented separately in round 15, see
  `docs/SMS_DELIVERY.md`.
