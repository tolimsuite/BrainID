# API Documentation Rules

These rules apply to the committed OpenAPI contract, typed clients and route-coverage checks.

- The public API prefix is fixed at `/apis/brainid.tolim.cn/v1`; it is independent of `VERSIONS`.
  The OpenAPI document filename derives from the application version through the OCI projection
  `MAJOR.MINOR.BUILD.PATCH-RYYYY` defined in `.agents/rules/versioning.md`.
- The committed contract lives at
  `api-docs/openapi/v3_0/apis_api_<MAJOR.MINOR.BUILD.PATCH-RYYYY>.json` (its `info.version` is the
  canonical `VERSIONS` string) and is the external HTTP contract the Rust applications serve.
- The typed web client is checked in under `web/packages/api-client`; update its `src/` and
  `entry/api-client.ts` alongside the contract. Verify it with
  `cargo run --locked -p openapi-client-check` (or `bun run openapi:check` from `web/`).
- Check static route coverage in the Rust applications with
  `python3 scripts/route-coverage.py` (it reads the committed OpenAPI document).
- The Rust workspace verifies the checked-in client against every OpenAPI operation and the base path.
- The Open Platform (`brainid-open-api`) serves the existing open-api routes plus the Admin
  Console, User Center and Authentication Center business surfaces from the committed contract.
  Management routes require an application access token with an explicit Open API scope; user
  self-service routes require a user OIDC JWT access token verified through Authentication Center
  introspection. Integration endpoints under `/integration/` add signed
  webhook subscriptions, read-only SCIM 2.0 synchronization and directory export. Details live in
  the committed OpenAPI contract; database changes require a new changelog file and registry entry
  in `crates/brainid-core/src/migrations.rs`.
