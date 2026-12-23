// Shared fixture definition for rust/scripts/e2e-jwt-seed.mjs and e2e-jwt-flow.mjs.
// The two apps, their protocol configs and the generated certificates are temporary:
// seed them before the Java-vs-Rust run and remove them with the seed script's --cleanup flag.
export const FIXTURE = Object.freeze({
  jwt: Object.freeze({
    appId: 'fd0f10a0-0000-4000-8000-0000000000d1',
    appCode: 'rt_jwt_e2e_app',
    appName: 'RT JWT E2E App',
    clientId: 'rt_jwt_e2e_client',
    clientSecret: 'rt_jwt_e2e_secret',
    configId: 'rt_jwt_e2e_config',
    certId: 'rt_jwt_e2e_cert',
    redirectUrl: 'https://app.example.test/jwt/sso',
    targetLinkUrl: 'https://app.example.test/jwt/target',
    postLogoutRedirectUri: 'https://app.example.test/jwt/logout',
    ttlSeconds: 300,
    bindingType: 'post',
    subjectType: 'user_id',
  }),
  saml: Object.freeze({
    appId: 'fd0f10a0-0000-4000-8000-0000000000d2',
    appCode: 'rt_saml_e2e_app',
    appName: 'RT SAML E2E App',
    clientId: 'rt_saml_e2e_client',
    clientSecret: 'rt_saml_e2e_secret',
    configId: 'rt_saml_e2e_config',
    certId: 'rt_saml_e2e_cert',
    spEntityId: 'https://sp.example.test/saml/metadata',
    acsUrl: 'https://sp.example.test/saml/acs',
    sloUrl: 'https://sp.example.test/saml/slo',
    ttlSeconds: 300,
    signAssertion: true,
  }),
});
