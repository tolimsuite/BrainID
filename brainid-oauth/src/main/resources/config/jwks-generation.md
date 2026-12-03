# Local OAuth JWK generation

The repository ships no production RSA private key. At startup the OAuth protocol
loads the JWK set from the absolute path in `BRAINID_JWKS_LOCATION`; when the
variable is absent, the bundled empty `keystore.jwks` is rejected and startup
fails instead of trusting a repository key.

Generate a local-only signing key:

```sh
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out /secure/path/oauth-signing.pem
openssl pkey -in /secure/path/oauth-signing.pem -pubout -out /secure/path/oauth-signing.pub.pem
```

Convert the key to a JWK set with your approved key tooling and store the private
JWK set outside the repository, readable only by the runtime account. Export its
absolute path as `BRAINID_JWKS_LOCATION` before starting `brainid-oauth`. Use the
same `JWT_SECRET` and `JWT_REFRESH_SECRET` values for OAuth and MGPT; never commit
the generated JWK set or secrets.
