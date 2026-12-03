# BrainID Gateway

The gateway listens on port `9000` by default and forwards only prefixed business API paths.

## Routes

| Route | Upstream | Paths |
| --- | --- | --- |
| OAuth authorization | `brainid-oauth` | `/apis/brainid.tolim.cn/v1alpha1/authz/**` |
| OAuth token and connection APIs | `brainid-oauth` | `/apis/brainid.tolim.cn/v1alpha1/oauth2/**`, `/apis/brainid.tolim.cn/v1alpha1/api/oauth/**` |
| OIDC user information | `brainid-oauth` | `/apis/brainid.tolim.cn/v1alpha1/api/connect/**` |
| Protocol metadata | `brainid-oauth` | `/apis/brainid.tolim.cn/v1alpha1/metadata/oauth/**`, `/apis/brainid.tolim.cn/v1alpha1/metadata/saml20/**`, `/apis/brainid.tolim.cn/v1alpha1/metadata/jwt/**` |
| Interactive login, token refresh, and logout | `brainid-oauth` | `/apis/brainid.tolim.cn/v1alpha1/sign/**`, `/apis/brainid.tolim.cn/v1alpha1/auth/token/refresh`, `/apis/brainid.tolim.cn/v1alpha1/force/logout`, `/apis/brainid.tolim.cn/v1alpha1/onlineticket/**`, `/apis/brainid.tolim.cn/v1alpha1/logout/saml` |
| Management API | `brainid-mgpt` | any other path under `/apis/brainid.tolim.cn/v1alpha1/**` |

## Upstreams

The gateway includes Spring Cloud LoadBalancer but no service discovery client. Its default
upstreams are therefore static local addresses:

- `BRAINID_OAUTH_URI`, default `http://localhost:9525`
- `BRAINID_MGPT_URI`, default `http://localhost:9526`

Set either variable to another `http://` or `https://` address in deployment. The `lb://` scheme is
supported only when a discovery client is added and registered with the gateway.

## Local start

Start `brainid-oauth`, `brainid-mgpt`, and then the gateway:

```bash
./gradlew :brainid-oauth:bootRun
./gradlew :brainid-mgpt:bootRun
./gradlew :brainid-gateway:bootRun
```

Health is available at `http://localhost:9000/actuator/health`.

## CORS

Credentialed CORS is allowed only for explicit origins. The defaults are
`https://sso.tolim.cn`, `https://mgpt.tolim.cn`, and the local frontend at
`http://localhost:4200`. Override `BRAINID_CORS_ALLOWED_ORIGIN_PATTERNS` with a comma-separated
list in every other deployment. Do not use `*` or a wildcard subdomain when
`allow-credentials=true`.
