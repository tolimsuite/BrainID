# Application crate parity notes

Ported crates: brainid-application-{core,cas,form,jwt,oidc,saml}; brainid-application-all remains crate re-exports.

## Spring wiring omitted

- `@Component`/`@Configuration` annotations, bean discovery, `ApplicationServiceLoader.setApplicationContext` and `addApplicationService(List<String> beanNameList)` are not ported. The Rust `ApplicationServiceLoader` is constructed explicitly from `Vec<Arc<dyn ApplicationService>>` and an `Arc<dyn AppRepository>`; lookups and the code cache are ported.
- `@Transactional` is not represented. Repository traits are async and the caller owns the transaction boundary. Java marks `create`, `saveConfig` and deletes as transactional; in this port a failure after the app-row update (for example a missing protocol config row) leaves that update in place unless the caller wraps the calls in one transaction.
- Spring cache annotations on the Java config repositories (`@CacheEvict` etc.) are persistence-adapter concerns and are not represented by the repository traits.
- `AuditContext.setContent` plus the audit aspect are not wired. Missing app/config paths still log `log.application.config.save_failed` through `tracing::error!`; the mgt audit middleware derives the same `Save application configuration`/`Update application` content suffix from the `app_not_exist` error returned by these services and the `appId` in the request body.
- Jakarta Bean Validation is replaced by `validate()` on each save parameter, returning `Vec<ValidationViolation>`. `save_config` converts violations into `BrainIdException` with code `constraint_violation_exception`, HTTP status 400 and the Java `ConstraintViolationException.getMessage()` text (`property: message` entries joined with `,`), so the audit failure result matches Java's `getMessage()` branch.
- Static `ContextService.getUcPublicBaseUrl()` / `getOidcPublicBaseUrl()` reads are replaced by constructor/argument injection (`uc_public_base_url`, `oidc_public_base_url`) into services and converters.
- `ApplicationServiceLoader` returns `Arc<dyn ApplicationService>`; downcasting from a protocol crate uses `ApplicationService::as_any`.

## Behavioural notes

- `ApplicationContextHolder` uses tokio task-local storage (`context::with_scope`, `set_context`, `reset_context`). Java's `ThreadLocal` set/reset calls outside a request scope become a `false` return from `set_context`/`reset_context` and `None` from `current()`; they never panic.
- Stored-config PO conversion requires the six protocol base fields (`appId`, `appName`, `clientId`, `clientSecret`, `appCode`, `appTemplate`). Missing values yield `AppConfigNotExistException` (`app_config_not_exist`) instead of a Java `@NonNull` NPE. Form `getProtocolConfig` also returns `app_not_exist` for a missing PO where the Java code lacked a null check and would NPE.
- Converter functions take public base URLs as arguments. CAS/JWT/OIDC/SAML TTL fields on get results are seconds strings; OIDC TTLs are minutes strings, as in Java. OIDC `getConfig` for a missing PO returns the empty result object, not null; its collection fields are `Option<Vec<String>>` so they serialize as null like Java.
- Protocol save parameters ignore unknown JSON fields (Jackson `FAIL_ON_UNKNOWN_PROPERTIES` disabled). Malformed config maps produce `BrainIdException` with the `unknown_exception` code, matching Java's wrap of the Jackson message.
- `saveConfig` merge semantics match Java per protocol: CAS/JWT/OIDC/SAML merge non-null converted fields into the stored entity and preserve base/audit fields; Form replaces the stored entity while copying id/appId/remark/createBy/createTime only; OIDC adds/removes `none` in `clientAuthMethods` from the effective `requireProofKey` flag.
- `AbstractProtocolConfig` is a standalone ported model because the concrete protocol configs duplicate the six common fields directly for struct-literal ergonomics; JSON is identical.
- Protocol config models serialize durations as ISO-8601 strings (for example `PT5M`) using `brainid_application_core::duration`, consistent with the communal entity models.
- OIDC `jwks` is `Vec<RsaJwk>` built from the stored RSA private/public key with base64url-no-pad components and `kid` = certificate entity id. The private key is precomputed when needed; a key conversion failure is wrapped as `error.application.oidc.jwk_select_failed`.
- X.500 issuer/subject strings use the Java `X500Principal.getName()` RFC 2253 order: `CN=app_<appCode>,OU=Identity,O=BrainID,L=Jinan,ST=Shandong,C=CN`. Certificate begin/end dates are stored as UTC naive datetimes (Java used the JVM local zone) and the serial is the epoch millisecond BigInteger.
- `@URL` validation approximates Hibernate's validator: null/empty is allowed by the URL check itself, absolute `http`/`https`/`ftp`/`file` URLs pass, relative and other schemes fail. Required/not-blank checks are applied separately as in the Java annotations.
- JWT `idTokenTimeToLive` keeps the Java `@Min(1)`/`@Max(84600)` bound. The message bundle has no dedicated range key for it (Java fell back to Hibernate's default text), so this port reports the range violation using `validation.application.id_token_ttl.required`; all other validation messages use the Java bundle keys.
- Missing generated IDs fall back to an empty string where Java's `String.valueOf(null)` produced `"null"`; repository implementations should assign ids on save.
- Java `AbstractApplicationService`'s `ObjectMapper` fields are unused and omitted.

## Test coverage

`cargo test -p brainid-application-core -p brainid-application-cas -p brainid-application-form -p brainid-application-jwt -p brainid-application-oidc -p brainid-application-saml`: 122 passing tests (core 19, cas 24, form 20, jwt 18, oidc 22, saml 19).
Each Java test is mirrored: description localization, delete removes access policies, save-param conversion, OIDC stored-config conversion, SAML enum deserialization. Added tests cover serde/equality for every config model, validation, get/save config merge behaviour, default creation values, certificate generation, OIDC RSA JWK, application context holder and service loader.