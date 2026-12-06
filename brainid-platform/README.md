# BrainID Platform SDK

The platform SDK is part of the root Gradle build and is published to a local Maven repository.

## Modules

| Module | Purpose |
|---|---|
| `brainid-platform-sdk-oauth` | OIDC client, PKCE, ID Token verification, OAuth servlet filter |
| `brainid-platform-sdk-spring` | Spring Boot auto-configuration and starter |

## Build and test

From the repository root:

```bash
./gradlew :brainid-platform:brainid-platform-sdk-oauth:test
./gradlew :brainid-platform:brainid-platform-sdk-spring:test
```

## Usage

Add the starter to a Spring Boot application:

```groovy
implementation 'cn.tolim.brainid:brainid-platform-sdk-spring:0.1.0-SNAPSHOT'
```

Configure the OIDC client and the filter paths:

```yaml
brainid:
  platform:
    enabled: true
    discovery-uri: https://oauth.example.com/apis/brainid.tolim.cn/v1alpha1/authz/oauth/v20/.well-known/openid-configuration
    client-id: order
    client-secret: ${BRAINID_CLIENT_SECRET}
    redirect-uri: https://app.example.com/brainid/callback
    post-logout-redirect-uri: https://app.example.com/
    excluded-paths:
      - /actuator/**
      - /assets/**
```

The filter redirects unauthenticated browser requests to BrainID, completes the authorization
code flow with PKCE, verifies the ID Token and keeps the token set in the servlet session.
Authorization is application-owned: use the authenticated identity, or standard OIDC claims,
to enforce local access rules. Roles and resource permissions are managed inside the BrainID
management console.

## IDE setup

The modules are included from the root `settings.gradle`. After opening the repository in
IntelliJ IDEA, reload all Gradle projects; do not open `brainid-platform` as a separate
project.