// Shared fixture definition for rust/scripts/e2e-oidc-app-seed.mjs and e2e-oidc-app.mjs.
// The app row/config/cert are temporary: create them with the seed script, remove them
// with its --cleanup flag after the Java-vs-Rust run.
export const FIXTURE = Object.freeze({
  appId: 'fd0f10a0-0000-4000-8000-0000000000a1',
  appCode: 'rt_oidc_e2e_app',
  appName: 'RT OIDC E2E App',
  clientId: 'rt_oidc_e2e_client',
  clientSecret: 'rt_oidc_e2e_secret',
  configId: 'rt_oidc_e2e_config',
  certId: 'rt_oidc_e2e_kid',
  redirectUri: 'https://app.example.test/callback',
  postLogoutRedirectUri: 'https://app.example.test/logout',
  requestedScope: 'openid profile email phone',
  consentScopes: ['profile', 'email'],
  accessTokenTtlSeconds: 1200,
  idTokenTtlSeconds: 900,
  refreshTokenTtlSeconds: 3600,
  authorizationCodeTtlSeconds: 300,
  deviceCodeTtlSeconds: 300,
});
