# External secrets and keystores

Do not commit private keys or production keystores to this repository.

- SAML signing keystore: set `BRAINID_SAML_IDP_KEYSTORE` to a readable
  `file:` URL outside the source tree, plus
  `BRAINID_SAML_IDP_KEYSTORE_PASSWORD` and
  `BRAINID_SAML_IDP_KEYSTORE_PRIVATE_KEY_PASSWORD`.
- JWT signing and refresh keys: provide `JWT_SECRET` and
  `JWT_REFRESH_SECRET` through the deployment secret manager. The management
  and OAuth services must receive the same values when they share tokens.
- The checked-in JWK set contains only the non-secret RSA public key required
  by the management service's OAuth client-management bean. It cannot sign
  tokens. OAuth token signing keys belong with the OAuth service.

Local SAML keystore generation:

```shell
keytool -genkeypair -alias brainid -keyalg RSA -keysize 3072 \
  -validity 825 -storetype PKCS12 \
  -keystore /secure/path/idp-keystore.p12 \
  -storepass "$BRAINID_SAML_IDP_KEYSTORE_PASSWORD" \
  -keypass "$BRAINID_SAML_IDP_KEYSTORE_PRIVATE_KEY_PASSWORD" \
  -dname "CN=idp.example.test,OU=BrainID,O=Example,L=Hangzhou,ST=Zhejiang,C=CN"
```

Set `brainid.saml.v20.idp.keystore.type=PKCS12` when using the generated
file. SAML remains disabled unless `brainid.saml.v20.enabled=true`; enabling
it with a missing or unreadable keystore fails startup.
