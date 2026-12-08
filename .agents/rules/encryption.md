# Encryption Rules

These rules apply whenever code performs encryption, decryption, hashing, message
authentication, digital signatures, random-number generation, key generation, or key storage.

## Mandatory Library

- Every cryptographic operation must use `spissatus4j` (`cn.tolim.spissatus4j`,
  https://github.com/tolimsuite/spissatus4j).
- A single repository-owned module is the only place allowed to declare the spissatus4j
  dependencies; it exposes facades, and every other module uses those facades. Other modules
  must not import `cn.tolim.spissatus4j` types.
- Declare the spissatus4j version once in the single dependency management location; build
  files reference it through that declaration.

## Prohibited

- Do not implement or copy cryptographic algorithms, modes, or padding.
- Do not call JCA/JCE or Bouncy Castle APIs directly, including `javax.crypto.*`,
  `java.security.MessageDigest`, `java.security.Signature`, `java.security.KeyPairGenerator`,
  `java.security.KeyStore`, and `org.bouncycastle.*`.
- Do not add another general-purpose cryptography library.
- Do not use ECB mode, DES, 3DES, RC4, MD5, or SHA-1 for any security purpose.
- Do not catch a cryptographic failure and continue with a fallback value or a weaker
  algorithm.
- Do not hardcode keys, passwords, or secrets in source code or configuration files.
- Do not compare secrets, tags, or digests with ordinary equality; use a constant-time
  comparison from the crypto facade.

## TLS and Certificate Parsing

- TLS trust store configuration for outbound connections uses the approved protocol SDK (for LDAP, UnboundID's trust manager); do not use `java.security.KeyStore` or `TrustManagerFactory` directly.
- Parsing an X.509 certificate to extract its SubjectPublicKeyInfo (`java.security.cert.CertificateFactory`) is allowed only in the SAML adapter, solely to import the SP's verification key into spissatus4j. Signature verification itself must still go through the spissatus4j facade.

## Required

- Use AEAD algorithms for symmetric encryption: AES-256-GCM, ChaCha20-Poly1305, or SM4-GCM.
- TOTP (RFC 6238) uses HMAC-SHA256 with a managed HMAC key imported through spissatus4j. The
  provisioning secret is returned once to the authenticator app; the server stores only the
  managed key identifier. HMAC-SHA1 is not permitted.
- Use a unique, never-reused nonce or IV per encryption operation.
- Obtain keys through spissatus4j key management; do not generate or store them ad hoc.
- Treat plaintext and key material as sensitive: never log them or include them in error
  messages.
- When spissatus4j lacks a required capability, stop and report it instead of building a
  workaround.

## Review

For every change that touches cryptography, confirm:

- the operation goes through spissatus4j and the repository's crypto facade;
- no direct JCA/JCE/Bouncy Castle import was introduced;
- no prohibited algorithm, hardcoded secret, or insecure fallback was added.