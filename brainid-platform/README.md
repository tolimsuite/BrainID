# BrainID Platform SDK

The platform SDK is part of the root Gradle build. IntelliJ IDEA will show the four modules with
Gradle module icons after a Gradle reimport.

## Modules

| Module | Purpose |
|---|---|
| `brainid-platform-sdk-core` | PDP client, authorization models, errors |
| `brainid-platform-sdk-sso` | OIDC client, PKCE, ID Token verification, SSO servlet filter |
| `brainid-platform-sdk-manifest` | Application manifest format, loader, validator, manifest endpoint |
| `brainid-platform-sdk-spring` | Spring Boot auto-configuration and starter |

## Build and test

From the repository root:

```bash
./gradlew :brainid-platform:brainid-platform-sdk-core:test
./gradlew :brainid-platform:brainid-platform-sdk-sso:test
./gradlew :brainid-platform:brainid-platform-sdk-manifest:test
./gradlew :brainid-platform:brainid-platform-sdk-spring:test
```

## IDE setup

The modules are included from the root `settings.gradle`. If IDEA still shows only the
`brainid-platform` directory, open the Gradle tool window and click **Reload All Gradle Projects**.
Do not open `brainid-platform` as a separate Gradle project.

## Manifest

The application defines its permission surface in `brainid-manifest.yaml`:

```yaml
appId: order
appName: Order
version: "1"

apiPermissions:
  - code: api:order:read
    name: Read orders
    method: GET
    path: /api/orders
  - code: api:order:refund
    name: Refund order
    method: POST
    path: /api/orders/*/refund

menuPermissions:
  - code: menu:order
    name: Orders
    path: /orders

buttonPermissions:
  - code: feature:order:refund
    name: Refund button
    parent: menu:order

dataPermissions:
  - code: dataset:order
    name: Order dataset
    dataset: order
    actions:
      - read
      - export
    fields:
      - owner_id
      - department_id
      - phone
```

The manifest is a **permission catalog**, not an authorization policy. It does not define roles,
role members, data scopes, or data policies. Those are managed by the BrainID management backend.

The manifest is validated at load time:

- permission codes are unique, lowercase, and do not contain `*`
- menu and button parents must exist
- dataset actions and fields use lower snake case
- dataset names must be valid lower snake case

Applications declare **what permissions exist**. Roles answer **who receives them**, and that is an
administrator decision in BrainID, not application code.

The SDK exposes the manifest at:

```text
GET /.well-known/brainid-manifest
```

The endpoint returns JSON. The application must expose it on the origin of its `loginUrl` (the SDK
does this by default). BrainID fetches `/.well-known/brainid-manifest` from that origin:

- after an application is created or updated
- every five minutes through the management scheduler
  (`brainid.job.cron.manifest-sync`, requires `brainid.job.cron.enable=true`)
- manually through `POST /apis/brainid.tolim.cn/v1alpha1/apps/{id}/manifest/sync`

The manifest is merged into the resource catalog: API permissions, menus, buttons, and dataset
permission codes. Missing entries are not deleted automatically. Roles, role members, and data
policies are configured by the BrainID management backend and are not imported from the application.

## OIDC and application identity

Applications are identified by the OIDC `client_id`. The manifest `appId` is the same value.

- Confidential web application: configure `client_id` and `client_secret`.
- Public SPA or mobile application: configure only `client_id` and use Authorization Code + PKCE.
- There is no application identity without `client_id`; OAuth/OIDC requires it.
- The manifest never contains the client secret.

The SDK only supports the normal BrainID unified-login redirect. It does not implement a local
login form, password grant, or a second login mechanism.

## Spring Boot

`brainid-platform-sdk-spring` reads `application.yml`:

```yaml
brainid:
  platform:
    enabled: true
    discovery-uri: https://sso.example.com/apis/brainid.tolim.cn/v1alpha1/authz/oauth/v20/.well-known/openid-configuration
    client-id: order # optional; defaults to the manifest appId
    client-secret: ${BRAINID_CLIENT_SECRET:} # omit for public clients
    redirect-uri: https://app.example.com/brainid/callback
    post-logout-redirect-uri: https://app.example.com/
    pdp-base-url: https://sso.example.com
    manifest-location: classpath:brainid-manifest.yaml
    manifest-path: /.well-known/brainid-manifest
    excluded-paths:
      - /health/**
      - /assets/**
    scopes:
      - openid
      - profile
      - email
    deny-unmapped-permissions: true
    permission-rules:
      - method: GET
        path: /api/orders
        permission: api:order:read
      - method: POST
        path: /api/orders/*/refund
        permission: api:order:refund
```

The starter creates:

- `BrainIdOidcClient`
- `BrainIdPdpClient`
- `BrainIdManifest`
- `BrainIdManifestServlet`
- `BrainIdSsoConfiguration`
- `BrainIdSsoFilter` registered at `/*`

The application has no login page and no user or permission tables. It only redirects to BrainID
through the filter and uses `BrainIdSsoContext` in controllers.

## Application code

```java
import cn.tolim.brainid.platform.sdk.servlet.BrainIdSsoContext;
import cn.tolim.brainid.platform.sdk.servlet.BrainIdSsoSession;

BrainIdSsoSession session = BrainIdSsoContext.session(request);
String userId = session.userId();
List<String> permissions = BrainIdSsoContext.permissions(request);
```

L4 row filters and column masks are available when a `BrainIdDataRequestResolver` bean is present:

```java
import cn.tolim.brainid.platform.sdk.model.DataRequest;
import cn.tolim.brainid.platform.sdk.servlet.BrainIdDataRequestResolver;
import org.springframework.context.annotation.Bean;

@Bean
BrainIdDataRequestResolver dataRequestResolver() {
    return request -> request.getRequestURI().startsWith("/api/orders")
            ? DataRequest.of("order", "read")
            : null;
}
```

The application data access layer must apply `BrainIdSsoContext.dataObligation(request)` before
querying, exporting, or caching data.

## Publish locally

```bash
./gradlew \
  :brainid-platform:brainid-platform-sdk-core:publishMavenJavaPublicationToLocalRepository \
  :brainid-platform:brainid-platform-sdk-sso:publishMavenJavaPublicationToLocalRepository \
  :brainid-platform:brainid-platform-sdk-manifest:publishMavenJavaPublicationToLocalRepository \
  :brainid-platform:brainid-platform-sdk-spring:publishMavenJavaPublicationToLocalRepository
```

Each module publishes to its own `build/repo` directory.
