# Encryption Rules

These rules apply whenever code performs encryption, decryption, hashing, message
authentication, digital signatures, random-number generation, key generation, or key storage.

## Approved Facade

- Use the project's approved cryptography library or facade for every cryptographic operation in
  server and application code.
- A single repository-owned module (`brainid-support::security`) is the only place allowed to
  declare the server's underlying cryptography dependencies; it exposes facades, and every other
  server module uses those facades. Other server modules must not import the underlying
  cryptography types. The official platform SDKs are independent client packages and own their
  cryptography in each SDK's `crypto/` module as described below.
- Declare the cryptography version once in the single dependency management location; build
  files reference it through that declaration.

## Prohibited

- Do not implement or copy cryptographic algorithms, modes, or padding in server or application
  code. The official platform SDKs are the only exception: their self-contained pure-language
  implementations stay isolated in each SDK's `crypto/` module and are covered by the shared
  conformance fixtures.
- Do not call low-level cryptography provider APIs directly from application code. Use the
  approved facade; only the facade module may touch the provider API it wraps.
- Do not add another general-purpose cryptography library.
- Do not use ECB mode, DES, 3DES, RC4, MD5, or SHA-1 for any security purpose.
- Do not catch a cryptographic failure and continue with a fallback value or a weaker
  algorithm.
- Do not hardcode keys, passwords, or secrets in source code or configuration files.
- Do not compare secrets, tags, or digests with ordinary equality; use a constant-time
  comparison from the approved facade or the SDK's isolated crypto module.

## Vendor Protocol Exceptions

These legacy vendor protocols mandate algorithms that would otherwise be prohibited. Each is
confined to the named module, routed through the approved facade where possible, and must not
spread to other code or be replaced without a vendor protocol revision:

- Tencent COS `q-sign-algorithm=sha1` uses HMAC-SHA1 over `SHA-1(httpString)` as required by the
  COS signature specification (`crates/brainid-communal/src/storage/providers/tencent_cos.rs`).
- Qiniu Kodo upload tokens use HMAC-SHA1 over the URL-safe base64 policy as required by the Qiniu
  upload token specification (`crates/brainid-communal/src/storage/providers/qiniu_kodo.rs`).
- DingTalk callbacks require AES-256-CBC with the IV taken from the first 16 bytes of the decoded
  AES key, a 32-byte PKCS#7-style padding block and a SHA-1 message signature; padding validation
  is strict (`crates/brainid-identity-source/brainid-identity-source-dingtalk/src/crypto.rs`).
- Feishu/Lark encrypted events use AES-256-CBC with `SHA-256(secret)` as the key and strict PKCS#7
  padding validation through the facade (`brainid_support::crypto::aes_cbc_decrypt_payload`).
- The Form protocol MD5 credential encoding is deprecated: new or updated configurations must not
  select MD5 (validation rejects it) and legacy usage emits a warning; it remains readable only for
  existing applications.

Legacy unprefixed AES-256-GCM ciphertext and legacy plaintext signing material remain readable
only for migration; all new writes use the versioned `v1:` envelope and encrypted signing keys.

## TLS and Certificates

- Configure TLS trust through the approved client library or protocol SDK; do not manage key
  stores or trust managers directly in application code.
- Parsing a certificate to extract public key material is allowed only in the integration
  adapter that needs it, and signature verification must still go through the approved facade.

## Required

- Use AEAD algorithms for symmetric encryption, such as AES-256-GCM or ChaCha20-Poly1305.
- Use a unique, never-reused nonce or IV per encryption operation.
- Obtain keys through the approved key-management facade; do not generate or store them ad hoc.
- Treat plaintext and key material as sensitive: never log them or include them in error
  messages.
- When the approved facade lacks a required capability, stop and report it instead of building a
  workaround.

## Platform SDK Cryptography

- The official SDKs under `platform/` are self-contained client packages. Keep each SDK's
  cryptography in its own `crypto/` module using only the language runtime's standard primitives
  (or approved Rust SDK crates), and never import SDK crypto modules or server crates into each
  other.
- SDK signature validation (ID tokens, logout JWTs, SAML XML DSig), XML canonicalization,
  encryption/decryption and challenge HMACs must follow `platform/SDK_CONTRACT.md` and the shared
  fixtures; never weaken signature, claim or certificate validation to make tests pass. Confine
  protocol-mandated constructions (for example SAML XML Encryption) to the protocol/SDK
  implementation and verify them against the shared fixtures.
- Test-only keys, tokens and SAML fixtures under `platform/contract-fixtures/` and SDK test
  directories must never be reused in production or outside their allowlisted test paths.

## Review

For every change that touches cryptography, confirm:

- the operation goes through the approved facade, or for platform SDK code through the SDK's
  isolated `crypto/` module and shared contract;
- no direct low-level cryptography import was introduced outside the facade module or the SDK
  `crypto/` modules;
- no prohibited algorithm, hardcoded secret, or insecure fallback was added.