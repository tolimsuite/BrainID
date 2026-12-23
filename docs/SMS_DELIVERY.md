# SMS delivery (round 15)

## What is wired

- `brainid-communal::message::sms` now mirrors the legacy provider package: `SmsParameters`,
  `SendSmsRequest`, `SmsResponse`, `SmsProviderSend`, `SmsNoneProviderSend`,
  `SmsSendProviderFactory` and the three typed provider configurations
  (`AliyunSmsProviderConfig`, `TencentSmsProviderConfig`, `QiNiuSmsProviderConfig`) with the
  legacy Bean Validation keys.
- `SmsParameters` is an ordered string map: its JSON form is an object that preserves
  insertion order. `RabbitMqSmsPublisher::publish_verify_code` therefore emits
  `verify_code`, `expire_time`, `phone` in legacy's map order (Tencent's positional
  `TemplateParamSet` depends on this), and blank phone numbers are skipped with
  `log.core.sms.skipped_empty_phone` before publishing.
- The three provider HTTP senders are implemented with `reqwest` (no vendor SDK):
  - **Aliyun** (`AliyunSmsProviderSend`): HTTP POST to `https://dysmsapi.aliyuncs.com` with the
    RPC query `Action=SendSms`, `Format=json`, `Version=2017-05-25`, `Timestamp`,
    `SignatureNonce`, `SignatureMethod=HMAC-SHA1`, `SignatureVersion=1.0`, `AccessKeyId`,
    `PhoneNumbers`, `SignName`, `TemplateCode`, `TemplateParam` (JSON object) and the
    percent-encoded HMAC-SHA1 `Signature`; headers `x-acs-version` and `x-acs-action`.
    `Code == "OK"` is success; HTTP errors use the SDK's `code: <status>, <message> request
    id: <id>` message shape.
  - **Tencent** (`TencentSmsProviderSend`): HTTP POST to `https://sms.tencentcloudapi.com/`
    with the Gson-shaped JSON body `PhoneNumberSet` (prefix `+86` unless the number starts
    with `+`), `SmsSdkAppId`, `TemplateId`, `SignName`, `TemplateParamSet` (values in
    parameter order), `ExtendCode`, `SessionContext`, `SenderId`; headers
    `Content-Type: application/json; charset=utf-8`, `Authorization: TC3-HMAC-SHA256 ...`
    (`content-type;host` signed headers), `X-TC-Action: SendSms`, `X-TC-Timestamp`,
    `X-TC-Version: 2021-01-11`, `X-TC-Region` and `X-TC-RequestClient: SDK_JAVA_3.2.72`.
    `SendStatusSet[0].Code == "Ok"` is success; a `Response.Error` maps to a failure response.
  - **Qiniu** (`QiNiuSmsProviderSend`): HTTP POST to `https://sms.qiniuapi.com/v1/message/single`
    with JSON `{template_id, mobile, parameters}`, `Content-Type: application/json`,
    `X-Qiniu-Date` and `Authorization: Qiniu <accessKey>:<signature>` where the signature is
    URL-safe base64 (no padding) of HMAC-SHA1 over the Qiniu v2 signing string (method, path,
    host, content type, sorted `X-Qiniu-*` headers, body). A non-empty `message_id` is success
    (`message = "success"`); otherwise it returns `message = "failure"` like legacy.
- `DatabaseSmsStore` loads `message.setting.sms_provider` from `brainid_setting`, parses it as
  the shared `SmsConfig` config model and decrypts the provider secret with
  `security.aes_secret` (Aliyun `accessKeySecret`; Tencent/Qiniu `secretKey`). Extra stored
  fields such as legacy Jackson's `type marker` are ignored by serde.
- `deliver_sms_event` implements the legacy `SmsMsgEventListener` flow: it removes `phone`,
  `template_code` and `content` from the event parameters, passes the remaining parameters to
  the configured provider, saves a `brainid_sms_send_record` row for every provider response
  (`content`, `result`, `success`, `send_time`, `provider`, `category = code`, `type`,
  `phone`, `remark = JSON of SmsResponse`) and returns an error when `success` is not `true`.
  A missing provider config behaves like `SmsNoneProviderSend`: `log.core.sms.no_response`,
  no record and a `message_send_error` failure. Provider failures log
  `log.core.sms.send_failed` after saving the failure record. That error propagates through
  `RabbitMqConsumerHandler`, which rejects the delivery without requeue so the existing
  dead-letter/retry topology retries it up to the legacy max of three attempts (no internal SMS
  retry loop, matching legacy).
- When a Rust publisher event does not carry `template_code`/`content` (the `SmsPublisher`
  API has no database access), the consumer resolves the template code from the stored
  `SmsConfig.templates` by `SmsType` and reconstructs `content` as the ordered JSON object of
  the event parameters plus `template_code`, matching legacy `SmsMsgEventPublish`. Missing
  templates fail with `error.core.sms.template_not_configured` and do not save a record.
  `build_sms_event` is also the shared helper for publisher-side event construction.
- `RabbitMqConsumerHandler` has `with_sms_delivery(...)`; auth, uc and mgt register
  `DatabaseSmsDelivery` (which dispatches onto the application Tokio runtime and blocks the
  consumer thread, as `DatabaseMailDelivery` does) when `BRAINID_RABBITMQ_*` is configured.
  Without those variables no consumer starts and no delivery is attempted.
- `GET /apis/brainid.tolim.cn/v1/setting/message/sms_provider/test` now validates as before,
  then builds the legacy test parameters (`verify_code=123456` and `expire_time` from
  `security.basic.verify_code_valid_time` for CODE types; `username=test` and a generated
  10-character password for welcome/reset-password notices; `expire_days=3` for
  `password_soon_expired_remind`), resolves the template with `build_sms_event`, publishes the
  event through RabbitMQ when configured, and otherwise sends it directly through
  `DatabaseSmsStore`/`deliver_sms_event`. Missing config/template surfaces legacy's
  `error.core.sms.template_not_configured`.

## Tests

- `crates/brainid-communal/src/message/sms.rs` covers ordered parameter round-trips, legacy
  validation keys for all three provider configs, factory selection and the none provider.
- Each provider module runs an in-process `tokio::net::TcpListener` HTTP server (no external
  network, ephemeral port) and asserts the method, URL/path, query/body, signing inputs and
  headers: Aliyun RPC query + recomputed HMAC-SHA1 signature, Tencent TC3 signature +
  `TemplateParamSet` order + `+86` phone handling, Qiniu signing string + URL-safe HMAC
  signature. They also cover non-OK codes, HTTP/API errors, missing credentials and
  Qiniu's empty `message_id`.
- `crates/brainid-core/src/message/sms.rs` uses the same local HTTP mock to verify delivery
  from a stored template config: resolved `template_code`, reconstructed `content`, stripped
  provider parameters, saved success/failure record fields (category, provider, result,
  remark, send time), failure propagation, missing config, missing template and event-supplied
  template/content precedence. `build_sms_event` and the mgt test-parameter builder have
  unit tests; `crates/brainid-core/src/message/rabbitmq.rs` tests SMS handler dispatch and
  error propagation plus payload ordering; `apps/brainid-mgt/src/services/setting.rs` tests
  the test-event builder.

## Remaining gaps

- The Rust RabbitMQ publishers still do not validate or enrich events with SMS template
  config at publish time: `RabbitMqSmsPublisher` has no database access. With RabbitMQ
  configured and no SMS template configured, an OTP send returns success and the message later
  fails in the consumer (retried/DLQ'd) instead of legacy `SmsMsgEventPublish` throwing
  `error.core.sms.template_not_configured` synchronously. Generic `publish` also inherits the
  BTreeMap-sorted parameter order; the verify-code path and the mgt test event are
  insertion-ordered like legacy.
- The reqwest senders cover the request/signing/response shapes exercised by the tests, and
  now match these SDK edge cases: Tencent responses without a `SendStatusSet` entry
  return no `SmsResponse` (the legacy provider's unchecked AIOOBE/NPE escapes, no send
  record is saved); Qiniu non-2xx responses are failures even when the body has a
  `message_id` (QiniuException caught → `"failure"`); Qiniu sends the
  `QiniuJava/7.19.0` user agent with 10 s connect / 30 s read timeouts and Tencent uses the
  SDK's 60 s connect timeout. Still approximated: no SDK retry logic, no `okhttp/4.x`
  user-agent string on Tencent, no generator runtime-specific TLS/connection-pool tuning, and protocol
  parse failures map to failure responses rather than unchecked parse exceptions;
  `SmsConfig.language` is parsed but the legacy SMS path does not use it for template
  selection. No external provider was called; there is no recorded legacy-vs-Rust HTTP replay
  for outbound SMS.
- The open-api app still has no RabbitMQ consumer wiring; `RabbitMqSmsPublisher` errors from
  a configured-but-unreachable broker are surfaced by the OTP flow like before.
