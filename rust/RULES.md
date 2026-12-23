# BrainID Rust port rules

- The Rust rewrite is standalone: it must never call Java, load the original jars, or read recorded cases at runtime.
- Directory layout is fixed: crates/brainid-application/{all,core,cas,form,jwt,oidc,saml}, crates/brainid-authentication/{all,core,dingtalk,feishu,mail,sms}, crates/brainid-identity-source/{all,core,dingtalk,feishu}, crates/brainid-protocol/{all,core,cas,form,jwt,oidc,saml}, crates/brainid-{audit,communal,core,rabbitmq,support,synchronizer}, apps/{brainid-auth,brainid-mgt,brainid-uc,brainid-open-api}.
- Crate dependency edges mirror the Gradle graph: support <- communal <- core <- audit; application-* depend on application-core, communal, support, audit, core; protocol-core depends on application-all, communal, core, support; protocol-* depend on protocol-core and audit; authentication-* depend on authentication-core; identity-source-* depend on identity-source-core; apps depend on their application modules.
- Public API prefix is /apis/brainid.tolim.cn/v1 and must be derived from one shared constant. Protocol, login/logout and actuator routes are outside it.
- JSON field names are camelCase. Success responses use brainid_support::result::ApiRestResult with status/message/result/success/requestId; do not invent a second envelope.
- Error text is internationalized through brainid_support::i18n::Messages over the existing brainid-communal message bundles. No hardcoded sentences in throw/error paths. Locale is resolved by cookie Locale-x122avmn, then Accept-Language, then zh-CN.
- Use brainid_support::i18n::with_locale plus Messages::get; handlers must install the resolved locale in the request task.
- Errors use brainid_support::exception::BrainIdException and its ExceptionStatus codes; HTTP mapping is owned by one boundary handler in each app.
- Parameterized SQL only (sqlx query/query_as with bind). Never build SQL from request strings.
- Passwords: Argon2id via argon2; legacy bcrypt/pbkdf2 verification remains accepted where the Java code accepted it. Never log credentials, tokens, or session identifiers.
- Timestamps: use chrono, UTC with explicit offset in transit; store timestamptz.
- Version comes from the root VERSIONS file; workspace version mirrors it and a parity test must guard the pair.
- Verify Rust changes with: cargo fmt --all --check; cargo clippy --workspace --all-targets -- -D warnings; cargo test --workspace. Verify overall with bash rust/scripts/verify-all.sh (fmt, clippy, cargo test, and the rust-anything app replays).
- Every ported behavior needs a Rust test that mirrors the Java test or an HTTP recording in rust/app-cases; do not claim equivalence without replay evidence.
- rust-anything artifacts live under rust/: RULES.md, DECISIONS.md, audit.jsonl, app-cases/.
