# brainid-protocol-oidc parity notes

This crate ports the portable domain logic from the Java `brainid-protocol-oidc` module plus the OAuth 2.0 authorization-server behaviours that module configures in Spring Security.

## Ported

- OAuth 2.0 constants, parameter names, error codes and localized error model.
- Authorization/token models: authorization code, access token, refresh token, OIDC ID token, token metadata, authorization state and invalidation semantics.
- Authorization code, refresh token, implicit and resource-owner password token exchange providers with the Java 30 second exchange lease, lock-key hashing, client checks, scope checks, token rotation, session-ID hashing and ID token issuance.
- PKCE authorization-request validation (S256, require_proof_key) and token-request code_verifier validation.
- Implicit request and password-grant converters/validators, including loopback redirect URI matching and error redirect attachment.
- Redis authorization service with the Java key layout, correlation sets, TTL rules (7-day ID-token hint, Java key hash suffixes, stale correlation cleanup), Redis consent service (10 minute TTL), scoped wrapper, in-memory authorization and consent services and a `KeyValueStore` trait for the Redis adapter.
- Registered-client model/settings, conversion from `OidcProtocolConfig` and `AppOidcConfigPO`, configured-client wrapper, pooled `RegisteredClientRepository` and in-memory repository.
- Token claims customizer: user_type, ID-token TTL, implicit nonce/sid/auth_time, scope-based email/phone/profile claims and user-detail refresh hook.
- Discovery metadata and per-application authorization-server settings derived from the shared communal endpoint constants.
- Opaque token introspection conversion, RFC 7662 token introspection model, token revocation provider, back-channel logout token claim/header builder and RP-initiated logout provider/validation.
- Authorization endpoint redirect builders (code success, error redirect, implicit fragment/query response).

## Gaps left to application wiring or later work

- Spring Security configurers, servlet filters, entry points, CSRF/cookie handling and the OpenAPI customizer are not ported. `brainid-auth` must register routes and middleware, use the provided endpoints from `AuthorizationServerSettings`, and map `OAuth2Error`/`OidcError` to HTTP at its single boundary handler.
- Redis transport is behind `KeyValueStore`. A concrete adapter over the workspace `redis` crate is not included; tests use `MemoryKeyValueStore`. The persisted authorization JSON schema is the Rust serde model, not Java Jackson's polymorphic class-name format, so existing Java Redis entries are not wire-compatible and should be flushed or migrated. Consent persistence stores a scope set rather than Spring's `SCOPE_*` authority strings.
- `OAuth2ClientAuthenticationConfigurer` behaviour is not ported: client secret basic/post parsing, JWT client assertion validation, public-client authentication and PKCE authenticator invocation must be implemented at the app boundary using `ClientPrincipal`, `RegisteredClient` and the PKCE helpers.
- Authorization-code request issuance and consent UI are not ported (Spring's `OAuth2AuthorizationCodeRequestAuthenticationProvider` and consent page flow). Token exchange for existing codes, PKCE validators and redirect builders are provided. Device authorization/verification flow providers are also not ported.
- JWT encoding/signing, JWK selection (`ClientJwkSource`) and the Authorization Server context filter are not ported. Token generation is represented by the `TokenGenerator` trait; `brainid-application-oidc` supplies `OidcProtocolConfig` including JWKS. `AuthorizationServerSettings::for_application` provides the context values.
- The user-info endpoint provider, OIDC client registration endpoint and OpenAPI customization are not ported.
- Back-channel logout delivery, the reactive/scheduled sender, session index (`SessionAuthorizationIndex`/`SessionIndexedAuthorizationService`) live in `brainid-auth`; logout token claims/header creation and session-ID hashing are ported here. RP-initiated logout session cleanup and redirect remain endpoint wiring, with redirect helpers in `LogoutAuthentication`.
- Audit event listeners (`OAuth2AuthenticationSuccessEventListener` and failure listener) and trace/debug logging are not ported; `brainid-audit` events belong to the app boundary.
- Java's Spring-generated logout/PKCE parameter exception descriptions are hardcoded strings or Spring messages; this crate resolves descriptions through the existing shared bundle key `error.protocol.oidc.oauth2_parameter` because the bundle is outside this crate's ownership. Add dedicated keys in `brainid-communal` if exact wording is required.

## Verification

`cargo fmt -p brainid-protocol-oidc`

`cargo test -p brainid-protocol-oidc` (107 tests: 55 unit + 52 integration)

`cargo clippy -p brainid-protocol-oidc --all-targets --no-deps -- -D warnings`

Java tests mirrored by name: `OAuth2AuthorizationDeserializerTest`, `IdTokenAuthenticationTimeTest`, `OAuth2AuthorizationCodeAuthenticationProviderTest`, `OAuth2AuthorizationImplicitRequestAuthenticationProviderTest`, `OAuth2AuthorizationImplicitRequestAuthenticationValidatorTest` (unit), `OAuth2RefreshTokenAuthenticationProviderTest`, `RedisOAuth2AuthorizationServiceTest` (unit), `OidcConfigRegisteredClientRepositoryWrapperTest` (unit), `OAuth2TokenCustomizerTest` (unit), and both converter tests (unit/integration).
