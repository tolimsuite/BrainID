# RabbitMQ transport, mail/SMS publishers and consumers (round 13)

## Transport and publisher (round 12)

- `brainid-rabbitmq` uses the workspace `lapin` 2.5.5 AMQP client (`crates/brainid-rabbitmq/src/amqp.rs`).
  `AmqpRabbitTemplate` implements the synchronous `RabbitTemplate` through a dedicated named OS thread
  with its own current-thread Tokio runtime, a lazy `Connection`/`Channel`, reconnect on the next
  publish after a failure, a durable topic exchange declaration for `brainid.events`, and publisher
  confirms with bounded connect/publish timeouts. `convert_and_send` sends UTF-8 JSON with
  `content_type = application/json` and persistent delivery; `send` maps content type, encoding,
  delivery mode and JSON-compatible headers onto AMQP properties.
- `brainid-rabbitmq::config::RabbitMqConfig` reads the standard legacy settings
  `BRAINID_RABBITMQ_HOST`, `BRAINID_RABBITMQ_PORT`, `BRAINID_RABBITMQ_USERNAME`,
  `BRAINID_RABBITMQ_PASSWORD`, `BRAINID_RABBITMQ_VIRTUALHOST`. When any of them is non-empty the
  defaults for the missing values are `localhost`, `5672`, `brainid`, `brainid`, `/`. When none is
  set the factory returns `None`.
- `brainid-core::message::rabbitmq` defines the legacy-shaped `MailMsgEvent`
  (`type`, `receiver`, `parameter`, `language`) and `SmsMsgEvent` (`type`, `parameter`) payloads and
  implements `MailPublisher`/`SmsPublisher` on `RabbitMqMailPublisher`/`RabbitMqSmsPublisher`.
  Mail messages go to exchange `brainid.events` with routing key `brainid.mail.send`; SMS messages
  use routing key `brainid.sms.send`.
- `brainid-auth` builds `RabbitMqPublisherFactory` in `build_state` and passes it to
  `CoreOtpPort::new_with_rabbitmq`. `brainid-mgt` stores the factory on `AppState` and uses it in
  `send_otp_via_redis`. Without RabbitMQ settings the old unavailable/log-only publishers stay in
  place, preserving the recorded `error.core.mail.not_configured` / SMS template behaviour.

## Consumers (round 13)

- `crates/brainid-rabbitmq/src/consumer.rs` declares the legacy `RabbitMqTopologyConfiguration`
  topology and starts lapin consumers on five queue families: the server-named, exclusive,
  auto-delete `configRefreshQueue` bound to `brainid.events` with `brainid.config.refresh`,
  the server-named `sessionRevokedQueue` (with the legacy dead-letter arguments) bound with
  `brainid.session.revoked`, the durable `brainid.mail.send` and `brainid.sms.send` queues, and the
  durable dead-letter queues `brainid.mail.send.dlq`, `brainid.sms.send.dlq`,
  `brainid.session.revoked.dlq`. Retry queues, dead-letter exchange `brainid.events.dlx` and all
  legacy queue arguments (TTL, single-active-consumer, dead-letter routing keys) are declared with the
  same AMQP types as legacy AMQP.
- Consumers use prefetch 1 and manual acknowledgements. A listener failure rejects the delivery
  without requeue (matching `legacy.rabbitmq.listener.simple.default-requeue-rejected=false`), so
  failed messages dead-letter to the legacy DLQ. Dead-letter consumers republish to the matching retry
  queue through `DeadLetterRetryPublisher` (header `brainid-retry-count`, max 3) and ack; a publish
  failure nacks with requeue. A connection or channel failure is logged and the session reconnects
  after 5 seconds, re-declaring the anonymous queues.
- `brainid_core::message::rabbitmq::RabbitMqConsumerHandler` dispatches decoded messages:
  `ConfigRefreshMessage` goes through `ConfigRefreshMessageListener` to a
  `brainid_rabbitmq::listener::ConfigRefreshRegistry`; `SessionRevokedMessage` goes through
  `SessionRevokedMessageListener` to the app's OIDC client session registry and local session
  registry; `MailMsgEvent` is passed to the registered `MailMessageDelivery` (round 14: SMTP
  delivery and send records, see `docs/MAIL_DELIVERY.md`); `SmsMsgEvent` is passed to the
  registered `SmsMessageDelivery` (round 15: Aliyun/Tencent/Qiniu HTTP provider delivery and
  send records, see `docs/SMS_DELIVERY.md`).
- `brainid-rabbitmq` itself also contains the `ConfigRefreshRegistry` implementation: named
  callbacks registered for the legacy `ConfigBeanNameConstants` names and `__REFRESH_ALL__`; a
  refresh-all invokes each registered cache callback once. In `brainid-auth` the callback reloads
  all `brainid_setting` rows into the shared `SnapshotSettings` used by `CoreOtpPort` (the only
  long-lived settings snapshot; UC/MGT read settings per request). `brainid-uc` and `brainid-mgt`
  wire an empty registry (the listener still decodes and logs the refresh).

## Session-revoked publishing and consumption (round 13)

- Auth session destruction publishes `{"sid":"<base64url(sha256(session id))>"}` to
  `brainid.events` with routing key `brainid.session.revoked` through
  `RabbitMqSessionRevokedNotifier` (or `SessionLogoutListener` where back-channel logout tokens
  are also sent). Publish failures are logged with `log.auth.oidc.session_revoked_publish_failed`
  and do not block the logout/termination.
- Publish call sites: auth `POST /apis/brainid.tolim.cn/v1/logout` (when RabbitMQ is configured it
  also runs the legacy `SessionLogoutListener` back-channel dispatch), OIDC `/connect/logout`
  (internal and app-scoped, after session removal and back-channel dispatch), auth
  `PgSessionRevocation::revoke_and_expire_sessions` for every expired session (the retained current
  session on reset is not notified), mgt `terminate_auth_and_mgt_sessions` and the mgt
  `/session/remove` auth-session deletions, and uc `RedisSessionTerminator::terminate_user_sessions`
  for the auth namespace. MGT-only and UC-only session deletions do not publish provider session ids.
- On the consumer side, `brainid-uc` registers `RedisOidcClientSessionRegistry` for
  `brainid:oidc:client-session:uc` and `RedisLocalSessionRegistry` for namespace `brainid:session`;
  `brainid-mgt` registers the same adapters for `brainid:oidc:client-session:mgt` and
  `brainid:mgt:session`. Processing `{"sid":...}` reads the `sid` index, removes matching
  registry entries and their `sid:`/`subject:` index members, then deletes the local sessions
  (session hash, `sessions:expires:` key and principal-index member). Redis errors propagate to the
  listener and reject the message without requeue so the DLQ retry path applies. Auth has no OIDC
  client session registry bean (as in legacy), so the auth listener parses and ignores the message.

## Configuration gating

When none of the `BRAINID_RABBITMQ_*` variables is non-empty, `RabbitMqPublisherFactory::from_env_if_configured`
returns `None` and the apps do not create an `AmqpRabbitTemplate`, do not spawn a consumer thread and
make no connection attempt; tests run without this environment variable set.
When any variable is set, auth, uc and mgt start consumers right after building their state. The
open-api app was not changed in this round and still has no consumer wiring.

## Local smoke tests (not part of cargo test)

Prerequisite: the local RabbitMQ container is running (`localhost:5672`, user/password `brainid`/`brainid`,
vhost `/`).

The round-12 publish smoke:

```sh
BRAINID_RABBITMQ_HOST=localhost BRAINID_RABBITMQ_PORT=5672 \
  BRAINID_RABBITMQ_USERNAME=brainid BRAINID_RABBITMQ_PASSWORD=brainid \
  BRAINID_RABBITMQ_VIRTUALHOST=/ \
  cargo run -p brainid-rabbitmq --example amqp_smoke
```

The round-13 consumer smoke (`examples/consumer_smoke.rs`) starts the real consumer runtime, waits
for its anonymous config-refresh/session-revoked queues, publishes both message types through the
events exchange and asserts the handler receives them; it also exercises the topology declaration
against the legacy-created queues:

```sh
BRAINID_RABBITMQ_HOST=localhost BRAINID_RABBITMQ_PORT=5672 \
  BRAINID_RABBITMQ_USERNAME=brainid BRAINID_RABBITMQ_PASSWORD=brainid \
  BRAINID_RABBITMQ_VIRTUALHOST=/ \
  cargo run -p brainid-rabbitmq --example consumer_smoke
```

The round-13 end-to-end consumer smoke (`brainid-core/examples/session_revocation_smoke.rs`) seeds
a temporary OIDC client-session registry entry and local session in Redis DB 9, starts the real
consumer handler, publishes `brainid.session.revoked` through the factory publisher, verifies the
registry entry, `sid:`/`subject:` indexes, local session hash, expiry key and principal-index member
are removed, and deletes any leftovers:

```sh
BRAINID_RABBITMQ_HOST=localhost BRAINID_RABBITMQ_PORT=5672 \
  BRAINID_RABBITMQ_USERNAME=brainid BRAINID_RABBITMQ_PASSWORD=brainid \
  BRAINID_RABBITMQ_VIRTUALHOST=/ \
  cargo run -p brainid-core --example session_revocation_smoke
```

Last local runs (round 13):

```text
rabbitmq consumer smoke ok: queue=configRefreshQueue,sessionRevokedQueue routing_key=brainid.config.refresh,brainid.session.revoked
rabbitmq + redis session revocation smoke ok: sid=round13-smoke-sid-8670
```

## Mail delivery (round 14)

- With `BRAINID_RABBITMQ_*` configured, auth, UC and MGT register
  `brainid_core::message::mail::DatabaseMailDelivery` on `RabbitMqConsumerHandler`. A consumed
  `MailMsgEvent` loads the stored `message.setting.email_provider` config (decrypting its secret
  with `security.aes_secret`), renders the default or stored `brainid_mail_template` subject and
  content with the event parameters, sends HTML mail over SMTP via lettre (host/port/username/
  password, `ssl` implicit TLS, From address = SMTP username with the rendered sender as personal
  name), applies legacy 4xx retry/backoff settings, then records a `brainid_mail_send_record` row
  (success or failure) and pauses `sendIntervalMillis`. Consumer failures propagate to the
  existing dead-letter/retry topology.
- The MGT `setting/message/mail_provider/test` endpoint now returns `error.core.mail.not_configured`
  without a stored provider, and otherwise publishes the legacy test event (random `verify_code` for
  the password mail types, `(TEST)`, `expire_days=3`, `verify_link`) through RabbitMQ or, when no
  broker is configured, sends it directly via the SMTP delivery path.
- Tests use an in-process `tokio::net::TcpListener` SMTP sink to assert envelope, headers, HTML
  body, retry/permanent failure and send-record behaviour. Full details and remaining gaps are in
  `docs/MAIL_DELIVERY.md`.

## Remaining gaps

- Mail provider config validation/language lookup remain absent from `RabbitMqMailPublisher`
  (the publisher language is fixed to `zh`). SMS delivery is wired in round 15
  (`docs/SMS_DELIVERY.md`), but SMS template lookup/enrichment remains absent from
  `RabbitMqSmsPublisher` and is resolved by the consumer instead. Mail consumer delivery reads
  custom templates from the database instead of the legacy Redis cache and renders `${}`
  template variables rather than full FreeMarker syntax (see `docs/MAIL_DELIVERY.md`).
- UC message gateway publishers remain log-only (round 12 scope); open-api consumers are not wired.
- Only plain `amqp://` URIs are built (no `BRAINID_RABBITMQ_SSL_*` TLS settings).
- legacy Session's Redis expiry-keyspace notifications are not reproduced, so sessions that expire
  purely by Redis TTL do not publish a session-revoked message (explicit logout/reset/termination
  paths do). Unknown ConfigRefresh bean names are ignored after decoding.
