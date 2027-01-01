# Platform SDK Rules

These rules apply to the official Python, Java and Rust SDKs under `platform/`.

- `platform/` contains the official Python, Java and Rust SDKs for business applications. They
  share one behavior contract in `platform/SDK_CONTRACT.md`; configuration semantics, protocol
  flows, validation rules, HTTP status codes, JSON shapes and error semantics must stay aligned
  across all three languages. Contract changes require updating all three implementations and
  the shared conformance fixtures together.
- Each SDK implements five-protocol login (OIDC authorization code + PKCE S256, SAML 2.0, CAS,
  JWT and Form), back-channel logout receiving and verification through `/connect/jwks`, L1
  challenge-response and L2 `session_check` verification, local logout handoff to
  `/connect/logout`, stateless bearer validation with `sid`/`sub`/`jti` revocation and optional
  introspection, an optional RabbitMQ logout consumer, an Open API client, and framework adapters.
- Keep SDK cores free of third-party and web-framework dependencies: Python uses the standard
  library in the core (RabbitMQ is an optional `pika` extra); Java uses the pure JDK core
  (Jakarta Servlet and Spring Boot are compile-only adapters, RabbitMQ uses `amqp-client`); Rust
  is an independent Cargo package with `axum` and `rabbitmq` (`lapin`) behind optional features.
  Never import server workspace crates into an SDK.
- `platform/contract-fixtures/` contains test-only key material, tokens and SAML responses shared
  by all three SDK suites. Never reuse them in production; `.gitleaks.toml` and `.semgrepignore`
  may exempt only those exact fixture paths with a concrete reason.
- Verify SDK changes with `bash platform/verify.sh` (Python `unittest` with Python 3.10+ and the
  optional `pika` RabbitMQ extra, Java Gradle tests with Java 17+, and the Rust SDK
  `cargo test --all-features` as an independent Cargo package) or the per-SDK commands documented
  in `README.md`; these suites are not part of `bash scripts/verify-all.sh` or CI, and are run for
  every change under `platform/` or to the shared contract/fixtures.
