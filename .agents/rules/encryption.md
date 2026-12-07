# Encryption Rules

These rules apply whenever code performs encryption, decryption, hashing, message authentication, digital signatures,
key generation, or key storage.

## Mandatory Library

- Every cryptographic operation must use `spissatus4j` (`cn.tolim.spissatus4j`).
- `brainid-communal-crypto` is the only module that may declare `spissatus4j` dependencies. Other modules use its facades
  and must not import `cn.tolim.spissatus4j` types.
- The library version is declared once in `gradle/libs.versions.toml`; module build files must reference it through the
  version catalog.

## Prohibited

- Do not implement or copy cryptographic algorithms.
- Do not call JCA/JCE or Bouncy Castle APIs directly, including `javax.crypto.*`, `java.security.MessageDigest`,
  `java.security.Signature`, `java.security.KeyPairGenerator`, `java.security.KeyStore`, and `org.bouncycastle.*`.
- Do not add another general-purpose cryptography library.
- Do not use ECB, DES, RC4, MD5, or SHA-1.
- Do not catch a cryptographic exception and continue with a fallback value or a weaker algorithm.
- Do not hardcode keys, passwords, or secrets in source code or configuration files.

## Required

- Use AEAD algorithms for symmetric encryption, such as AES-256-GCM, ChaCha20-Poly1305, or SM4-GCM.
- Obtain keys through spissatus4j key management; do not generate or store them ad hoc.
- Treat plaintext and key material as sensitive: never log them or include them in exception messages.
- When spissatus4j lacks a required capability, stop and report it instead of implementing a workaround.

## Interop exception

See `docs/adr/0001-keystore-x509-interop.md` for context and consequences.

The only permitted JCA/JCE interop boundary is:

- `cn.tolim.brainid.communal.crypto.keystore`
- `cn.tolim.brainid.communal.crypto.cert`

Those packages may use `java.security.KeyStore`, `java.security.cert.*`, `CertificateFactory`, and
`KeyFactory` only for loading, parsing, cloning, trust-entry import, serialization, and lookup of
keystores, certificates, and key material. The exception exists because the OpenSAML 5 SAML stack
requires a `java.security.KeyStore` and spissatus4j 0.1.0 has no equivalent X.509 keystore loader.

Inside the boundary, `Cipher`, `Signature`, `MessageDigest`, `KeyPairGenerator`, `SecureRandom`,
`javax.crypto.*`, and Bouncy Castle APIs remain prohibited for cryptographic operations. Signing,
verification, encryption, decryption, hashing, MACs, and key generation must use spissatus4j.

Outside the boundary, no new JCA/JCE or Bouncy Castle import is permitted. Other modules use the
crypto facades or the opaque keystore callback API. Existing legacy usage is recorded in
`CryptoInteropBoundaryTest`; adding to that baseline is not permitted.

An already-loaded `java.security.cert.X509Certificate` may be stored or passed to a library as an
opaque value in the existing SAML data and transport layers. Loading, parsing, validating,
converting, or otherwise inspecting it must stay in the interop packages.

## Review

For every change that touches cryptography, confirm:

- the dependency is `spissatus4j` and its version comes from `gradle/libs.versions.toml`;
- no direct JCA/JCE/BouncyCastle import was introduced outside the interop boundary;
- the interop boundary test passes and its legacy baseline did not grow;
- no prohibited algorithm, hardcoded secret, or fallback was added.
